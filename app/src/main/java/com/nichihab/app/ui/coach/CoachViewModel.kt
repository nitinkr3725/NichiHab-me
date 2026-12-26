package com.nichihab.app.ui.coach
import android.app.admin.DevicePolicyManager
import android.app.usage.*
import android.content.*
import android.os.Build
import androidx.lifecycle.*
import com.nichihab.app.data.local.db.dao.*
import com.nichihab.app.data.local.db.entity.*
import com.nichihab.app.service.*
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

data class ChatMsg(val isUser: Boolean, val text: String)
data class AppUsageItem(val pkg: String, val name: String, val mins: Int)
data class CoachUiState(
    val todayFocusMins: Int = 0, val streakDays: Int = 0, val bestStreak: Int = 0,
    val last7Days: List<Pair<String, Int>> = emptyList(),
    val screenTimeApps: List<AppUsageItem> = emptyList(), val totalScreenMins: Int = 0, val needsUsagePerm: Boolean = false,
    val messages: List<ChatMsg> = listOf(ChatMsg(false, "I'm your Focus Coach. Ask me to plan a 3h deep-work block, review your habits, or add tasks & block distractions.")),
    val isLoading: Boolean = false, val reelsEnabled: Boolean = true, val reelsBlockedToday: Int = 0,
    val isAdminActive: Boolean = false, val apiKey: String = "", val statusNote: String = ""
)

@HiltViewModel
class CoachViewModel @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val sessionDao: SessionDao, private val taskDao: TaskDao, private val blockedAppDao: BlockedAppDao
) : ViewModel() {
    private val _ui = MutableStateFlow(CoachUiState()); val ui = _ui.asStateFlow(); val pomo = PomodoroStateHolder.state
    init { observeStats(); refreshScreenTime(); refreshControls() }
    private fun dayFmt() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getDefault() }
    private fun observeStats() = viewModelScope.launch {
        sessionDao.observeAllSessions().collect { sessions ->
            val fmt = dayFmt(); val today = fmt.format(Date())
            val byDay = sessions.groupBy { it.date }.mapValues { e -> (e.value.sumOf { it.earnedSeconds } / 60L).toInt() }.toMutableMap()
            byDay[today] = (byDay[today] ?: 0) + CoachPrefs.getPomodoroMinutesToday(ctx)
            val cal = Calendar.getInstance(TimeZone.getDefault())
            val last7 = (6 downTo 0).map { d -> val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -d) }; SimpleDateFormat("EEE", Locale.US).format(c.time) to (byDay[fmt.format(c.time)] ?: 0) }
            var cur = 0; var best = 0; var run = 0
            for (d in 0..60) {
                val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -d) }
                if ((byDay[fmt.format(c.time)] ?: 0) >= 180) { run++; if (d == run - 1) cur = run; if (run > best) best = run } else run = 0
            }
            _ui.update { it.copy(todayFocusMins = byDay[today] ?: 0, streakDays = cur, bestStreak = best, last7Days = last7) }
        }
    }
    fun startPomo(mins: Int) { val i = Intent(ctx, PomodoroService::class.java).apply { action = "START"; putExtra("mins", mins) }; if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i) }
    fun pausePomo() { ctx.startService(Intent(ctx, PomodoroService::class.java).apply { action = "PAUSE" }) }
    fun resetPomo(mins: Int) { ctx.startService(Intent(ctx, PomodoroService::class.java).apply { action = "RESET"; putExtra("mins", mins) }) }
    fun refreshScreenTime() = viewModelScope.launch(Dispatchers.IO) {
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val cal = Calendar.getInstance(TimeZone.getDefault()).apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        val events = usm.queryEvents(cal.timeInMillis, System.currentTimeMillis()); val startMap = HashMap<String, Long>(); val durMap = HashMap<String, Long>(); val ev = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(ev); val p = ev.packageName ?: continue
            if (ev.eventType == 1) startMap[p] = ev.timeStamp
            else if (ev.eventType == 2 || ev.eventType == 23) startMap.remove(p)?.let { s -> if (ev.timeStamp > s) durMap[p] = (durMap[p] ?: 0L) + (ev.timeStamp - s) }
        }
        val pm = ctx.packageManager
        val list = durMap.entries.filter { it.value >= 60_000L && it.key != ctx.packageName }.sortedByDescending { it.value }.take(8).map { (pkg, ms) ->
            AppUsageItem(pkg, runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg.substringAfterLast('.')), (ms / 60_000L).toInt())
        }
        _ui.update { it.copy(screenTimeApps = list, totalScreenMins = (durMap.values.sum() / 60_000L).toInt(), needsUsagePerm = durMap.isEmpty()) }
    }
    fun blockApp(pkg: String, name: String) = viewModelScope.launch(Dispatchers.IO) { blockedAppDao.insert(BlockedAppEntity(packageName = pkg, appName = name, isBlocked = true, addedAt = System.currentTimeMillis())); _ui.update { it.copy(statusNote = "Blocked $name") } }
    fun sendMessage(text: String) {
        val q = text.trim(); if (q.isEmpty()) return
        _ui.update { it.copy(messages = it.messages + ChatMsg(true, q), isLoading = true) }
        viewModelScope.launch {
            val s = _ui.value
            val sys = "You are NichiHab AI Focus Coach (TZ: ${TimeZone.getDefault().id}, Today focus: ${s.todayFocusMins}/180m, Streak: ${s.streakDays}d, Screen time: ${s.totalScreenMins}m). Be concise & motivating. To add a task include [ADD_TASK: title]. To block an app include [BLOCK_APP: appname]."
            val reply = CoachAiClient.chat(ctx, sys, q).getOrElse { "Error: ${it.message}" }
            Regex("\\[ADD_TASK:\\s*([^\\]]+)\\]").findAll(reply).forEach { m -> taskDao.insert(TaskEntity(title = m.groupValues[1].trim(), emoji = "⚡", goalType = "deep_work", isCustom = true, estimatedMinutes = 25, rewardMinutes = 10, sessionId = sessionDao.getLatestSession()?.id ?: 0L)) }
            Regex("\\[BLOCK_APP:\\s*([^\\]]+)\\]").findAll(reply).forEach { m -> val t = m.groupValues[1].trim().lowercase(); s.screenTimeApps.firstOrNull { it.name.lowercase().contains(t) || it.pkg.lowercase().contains(t) }?.let { blockApp(it.pkg, it.name) } }
            _ui.update { it.copy(messages = it.messages + ChatMsg(false, reply), isLoading = false) }
        }
    }
    fun refreshControls() {
        val active = (ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager).isAdminActive(ComponentName(ctx, NichiHabDeviceAdminReceiver::class.java))
        _ui.update { it.copy(reelsEnabled = CoachPrefs.isReelsBlockerEnabled(ctx), reelsBlockedToday = CoachPrefs.getReelsBlockedToday(ctx), isAdminActive = active, apiKey = CoachPrefs.getCustomApiKey(ctx)) }
    }
    fun toggleReels(on: Boolean) { CoachPrefs.setReelsBlockerEnabled(ctx, on); refreshControls() }
    fun saveApiKey(k: String) { CoachPrefs.setCustomApiKey(ctx, k); _ui.update { it.copy(apiKey = k.trim(), statusNote = "API key saved") } }
    fun disableAdminOffFocus() = viewModelScope.launch {
        if (sessionDao.getLatestSession()?.status == "ACTIVE" || pomo.value.isRunning) { _ui.update { it.copy(statusNote = "Finish Focus Time before disabling lock") }; return@launch }
        (ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager).removeActiveAdmin(ComponentName(ctx, NichiHabDeviceAdminReceiver::class.java))
        refreshControls(); _ui.update { it.copy(statusNote = "Uninstall lock disabled") }
    }
}
