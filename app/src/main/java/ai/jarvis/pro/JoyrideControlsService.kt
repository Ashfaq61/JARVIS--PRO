package ai.jarvis.pro

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * Optional, user-enabled accessibility bridge for JARVIS.
 * It exposes only Android global navigation actions; it does not read screen text,
 * click arbitrary controls, or collect UI content.
 */
class JoyrideControlsService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeService = this
    }

    override fun onDestroy() {
        if (activeService === this) activeService = null
        super.onDestroy()
    }

    fun performControl(action: String): Boolean = when (action) {
        ACTION_BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
        ACTION_HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
        ACTION_NOTIFICATIONS -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
        ACTION_QUICK_SETTINGS -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
        else -> false
    }

    companion object {
        const val ACTION_BACK = "joyride_back"
        const val ACTION_HOME = "joyride_home"
        const val ACTION_NOTIFICATIONS = "joyride_notifications"
        const val ACTION_QUICK_SETTINGS = "joyride_quick_settings"

        @Volatile private var activeService: JoyrideControlsService? = null

        fun isEnabled(): Boolean = activeService != null

        fun perform(action: String): Boolean = activeService?.performControl(action) ?: false
    }
}
