package com.nichihab.app.service
import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityNodeInfo
import com.nichihab.app.ui.coach.CoachPrefs
import java.util.ArrayDeque
object ReelsShortsBlocker {
    private var lastBlockMs = 0L
    private val browsers = setOf("com.android.chrome","com.brave.browser","com.sec.android.app.sbrowser","com.microsoft.emmx","org.mozilla.firefox","com.opera.browser","com.vivaldi.browser","com.duckduckgo.mobile.android")
    fun checkAndBlock(service: AccessibilityService, pkg: String): Boolean {
        if (!CoachPrefs.isReelsBlockerEnabled(service)) return false
        val now = System.currentTimeMillis(); if (now - lastBlockMs < 1200L) return false
        if (pkg == "com.zhiliaoapp.musically" || pkg == "com.ss.android.ugc.trill") return block(service, now)
        val root = service.rootInActiveWindow ?: return false
        val hit = when {
            pkg.contains("youtube") -> scan(root) { id, _ -> id.contains("reel_recycler") || id.contains("reel_player") || id.contains("reel_watch_fragment") || id.contains("shorts_player") || id.contains("reel_progress_bar") }
            pkg == "com.instagram.android" -> scan(root) { id, _ -> id.contains("clips_viewer") || id.contains("clips_video") || id.contains("clips_swipe") }
            pkg == "com.facebook.katana" || pkg == "com.facebook.lite" -> scan(root) { id, d -> id.contains("reels") || d.contains("reels") }
            pkg == "com.snapchat.android" -> scan(root) { id, _ -> id.contains("spotlight") }
            pkg in browsers -> scan(root) { _, tx -> tx.contains("/shorts/") || tx.contains("instagram.com/reels") || tx.contains("facebook.com/reel") || tx.contains("tiktok.com") }
            else -> false
        }
        return if (hit) block(service, now) else false
    }
    private fun scan(root: AccessibilityNodeInfo, match: (String, String) -> Boolean): Boolean {
        val q = ArrayDeque<AccessibilityNodeInfo>(); q.add(root); var n = 0
        while (q.isNotEmpty() && n < 90) {
            val cur = q.removeFirst(); n++
            val id = cur.viewIdResourceName?.lowercase() ?: ""
            val txt = ((cur.text?.toString() ?: "") + " " + (cur.contentDescription?.toString() ?: "")).lowercase()
            if (match(id, txt)) return true
            for (i in 0 until cur.childCount) cur.getChild(i)?.let { q.add(it) }
        }
        return false
    }
    private fun block(service: AccessibilityService, now: Long): Boolean {
        lastBlockMs = now; CoachPrefs.incrementReelsBlocked(service)
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK); return true
    }
}
