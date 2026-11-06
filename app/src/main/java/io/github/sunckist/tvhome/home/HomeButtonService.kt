package io.github.sunckist.tvhome.home

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import io.github.sunckist.tvhome.MainActivity
import io.github.sunckist.tvhome.apps.loadAllTvApps
import io.github.sunckist.tvhome.photos.PhotoLibrary
import kotlin.concurrent.thread

/**
 * Makes TV Home act as the home screen: the remote's Home button opens it, and so does
 * turning the TV on.
 *
 * Google TV has no setting for choosing a home app, so this accessibility service
 * catches the Home key before the system sees it. Turning the service off in
 * Settings → Accessibility restores the normal behaviour.
 */
class HomeButtonService : AccessibilityService() {

    // The TV's power button usually puts it in standby rather than shutting it down,
    // so "turning on" is the screen coming back on, not a new boot.
    private val screenOnReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = takeOverScreen()
    }

    /** The system's own home screen, which opens itself when the TV starts. */
    private var systemHome: ComponentName? = null

    /** Until this time, the system's home screen is replaced by TV Home whenever it appears. */
    private var guardUntil = 0L

    override fun onServiceConnected() {
        systemHome = findSystemHome()
        registerReceiver(screenOnReceiver, IntentFilter(Intent.ACTION_SCREEN_ON))

        // Render the app banners ahead of time so the home screen shows them right away.
        thread(name = "preload-apps") { loadAllTvApps(applicationContext) }
        PhotoLibrary.refresh(this)

        // The service also connects after an app update or when it's switched on in
        // Settings; only take over the screen when this is part of starting the TV.
        if (SystemClock.elapsedRealtime() < BOOT_WINDOW_MS) takeOverScreen()
    }

    override fun onDestroy() {
        unregisterReceiver(screenOnReceiver)
        super.onDestroy()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_HOME) return false

        if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) openHome()
        // Consume both down and up so the system never opens its own home screen.
        return true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (SystemClock.elapsedRealtime() > guardUntil) return

        val home = systemHome ?: return
        if (event.packageName == home.packageName && event.className == home.className) openHome()
    }

    override fun onInterrupt() = Unit

    /**
     * Opens TV Home, and keeps it open for a while. When the TV starts, Google's launcher
     * opens its own home screen shortly after, sometimes after TV Home is already showing.
     */
    private fun takeOverScreen() {
        guardUntil = SystemClock.elapsedRealtime() + GUARD_MS
        openHome()
    }

    private fun openHome() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
    }

    private fun findSystemHome(): ComponentName? {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val info = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo ?: return null
        return ComponentName(info.packageName, info.name)
    }

    private companion object {
        const val BOOT_WINDOW_MS = 3 * 60 * 1000L
        const val GUARD_MS = 15 * 1000L
    }
}
