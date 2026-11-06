package io.github.sunckist.tvhome.home

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import io.github.sunckist.tvhome.MainActivity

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
        override fun onReceive(context: Context, intent: Intent) = openHome()
    }

    override fun onServiceConnected() {
        registerReceiver(screenOnReceiver, IntentFilter(Intent.ACTION_SCREEN_ON))

        // The service also connects after an app update or when it's switched on in
        // Settings; only take over the screen when this is part of starting the TV.
        if (SystemClock.elapsedRealtime() < BOOT_WINDOW_MS) openHome()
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

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    private fun openHome() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
    }

    private companion object {
        const val BOOT_WINDOW_MS = 3 * 60 * 1000L
    }
}
