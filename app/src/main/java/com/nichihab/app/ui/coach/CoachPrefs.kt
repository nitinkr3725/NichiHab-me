package com.nichihab.app.ui.coach
import android.content.Context
import java.text.SimpleDateFormat
import java.util.*
object CoachPrefs {
    private fun p(c: Context) = c.getSharedPreferences("nichihab_coach_prefs", Context.MODE_PRIVATE)
    private fun day() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getDefault() }.format(Date())
    fun getCustomApiKey(c: Context) = p(c).getString("custom_api_key", "") ?: ""
    fun setCustomApiKey(c: Context, k: String) = p(c).edit().putString("custom_api_key", k.trim()).apply()
    fun isReelsBlockerEnabled(c: Context) = p(c).getBoolean("reels_blocker", true)
    fun setReelsBlockerEnabled(c: Context, on: Boolean) = p(c).edit().putBoolean("reels_blocker", on).apply()
    fun getReelsBlockedToday(c: Context) = p(c).getInt("reels_cnt_${day()}", 0)
    fun incrementReelsBlocked(c: Context) { val k = "reels_cnt_${day()}"; p(c).edit().putInt(k, p(c).getInt(k, 0) + 1).apply() }
    fun getPomodoroMinutesToday(c: Context) = p(c).getInt("pomo_min_${day()}", 0)
    fun addPomodoroMinutes(c: Context, m: Int) { val k = "pomo_min_${day()}"; p(c).edit().putInt(k, p(c).getInt(k, 0) + m).apply() }
}
