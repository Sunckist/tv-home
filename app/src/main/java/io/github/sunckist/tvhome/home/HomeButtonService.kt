package io.github.sunckist.tvhome.home

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import io.github.sunckist.tvhome.MainActivity

/**
 * Makes the remote's Home button open TV Home instead of the Google TV home screen.
 *
 * Google TV has no setting for choosing a home app, so this accessibility service
 * catches the Home key before the system sees it. Turning the service off in
 * Settings → Accessibility restores the normal behaviour.
 */
class HomeButtonService : AccessibilityService() {

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_HOME) return false

        if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            )
        }
        // Consume both down and up so the system never opens its own home screen.
        return true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit
}
