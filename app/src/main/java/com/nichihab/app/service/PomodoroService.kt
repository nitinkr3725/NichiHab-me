package com.nichihab.app.service
import android.app.*
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.nichihab.app.ui.coach.CoachPrefs
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class PomodoroState(val isRunning: Boolean = false, val isBreak: Boolean = false, val remainingSec: Int = 25 * 60, val totalSec: Int = 25 * 60, val focusMins: Int = 25)
object PomodoroStateHolder {
    private val _state = MutableStateFlow(PomodoroState()); val state = _state.asStateFlow()
    fun update(fn: (PomodoroState) -> PomodoroState) { _state.value = fn(_state.value) }
}
class PomodoroService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default); private var job: Job? = null
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "START" -> {
                val mins = intent.getIntExtra("mins", PomodoroStateHolder.state.value.focusMins)
                val cur = PomodoroStateHolder.state.value
                val sec = if (!cur.isRunning && cur.remainingSec == cur.totalSec) mins * 60 else cur.remainingSec
                PomodoroStateHolder.update { it.copy(isRunning = true, remainingSec = sec, totalSec = if (it.isBreak) it.totalSec else mins * 60, focusMins = mins) }
                startForeground(7701, buildNotif()); startLoop()
            }
            "PAUSE" -> { job?.cancel(); PomodoroStateHolder.update { it.copy(isRunning = false) }; stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
            "RESET" -> { job?.cancel(); val mins = intent.getIntExtra("mins", PomodoroStateHolder.state.value.focusMins); PomodoroStateHolder.update { PomodoroState(false, false, mins * 60, mins * 60, mins) }; stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
        }
        return START_STICKY
    }
    private fun startLoop() {
        job?.cancel()
        job = scope.launch {
            while (PomodoroStateHolder.state.value.isRunning) {
                delay(1000L); val s = PomodoroStateHolder.state.value
                if (s.remainingSec > 1) { PomodoroStateHolder.update { it.copy(remainingSec = it.remainingSec - 1) }; getSystemService(NotificationManager::class.java)?.notify(7701, buildNotif()) }
                else {
                    if (!s.isBreak) { CoachPrefs.addPomodoroMinutes(this@PomodoroService, s.focusMins); PomodoroStateHolder.update { it.copy(isRunning = false, isBreak = true, remainingSec = 300, totalSec = 300) } }
                    else PomodoroStateHolder.update { it.copy(isRunning = false, isBreak = false, remainingSec = it.focusMins * 60, totalSec = it.focusMins * 60) }
                    stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); break
                }
            }
        }
    }
    private fun buildNotif(): Notification {
        val ch = "nichihab_pomo"
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java)?.createNotificationChannel(NotificationChannel(ch, "Focus Timer", NotificationManager.IMPORTANCE_LOW))
        val s = PomodoroStateHolder.state.value
        return NotificationCompat.Builder(this, ch).setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(if (s.isBreak) "NichiHab Break" else "NichiHab Deep Focus").setContentText("%02d:%02d remaining".format(s.remainingSec / 60, s.remainingSec % 60)).setOngoing(true).build()
    }
    override fun onDestroy() { job?.cancel(); scope.cancel(); super.onDestroy() }
}
