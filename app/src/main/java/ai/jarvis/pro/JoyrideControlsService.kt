package ai.jarvis.pro

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class JoyrideControlsService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
    override fun onServiceConnected() { super.onServiceConnected(); activeService = this }
    override fun onDestroy() { if (activeService === this) activeService = null; super.onDestroy() }

    fun performControl(action: String): Boolean = when (action) {
        ACTION_BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
        ACTION_HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
        ACTION_NOTIFICATIONS -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
        ACTION_QUICK_SETTINGS -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
        else -> false
    }

    fun readScreen(): String {
        val root = rootInActiveWindow ?: return "No active screen. Unlock the phone and open an app."
        val out = StringBuilder()
        var count = 0
        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || count >= 100 || out.length > 5000) return
            val secret = n.isPassword || n.className?.toString()?.contains("Password", true) == true
            val value = if (secret) "" else n.text?.toString().orEmpty().ifBlank { n.contentDescription?.toString().orEmpty() }
            if (value.isNotBlank()) {
                out.append("  ".repeat(depth.coerceAtMost(6))).append(value)
                if (n.isClickable) out.append(" [clickable]")
                if (n.isScrollable) out.append(" [scrollable]")
                out.append('\n'); count++
            }
            for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
        }
        walk(root, 0)
        return out.toString().ifBlank { "No readable text found on this screen." }
    }

    fun clickText(label: String): Boolean {
        val root = rootInActiveWindow ?: return false
        for (match in root.findAccessibilityNodeInfosByText(label)) {
            var n: AccessibilityNodeInfo? = match
            repeat(8) {
                if (n != null && n.isClickable && n.isEnabled && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
                n = n?.parent
            }
        }
        return false
    }

    fun typeText(value: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val field = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        if (!field.isEditable || field.isPassword || value.isEmpty()) return false
        return field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        })
    }

    fun scroll(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        fun find(n: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (n == null) return null
            if (n.isScrollable) return n
            for (i in 0 until n.childCount) find(n.getChild(i))?.let { return it }
            return null
        }
        val n = find(root) ?: root
        return n.performAction(if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
    }

    fun swipe(direction: String): Boolean {
        val w = resources.displayMetrics.widthPixels.toFloat()
        val h = resources.displayMetrics.heightPixels.toFloat()
        val cx = w / 2
        val (x1,y1,x2,y2) = when(direction) {
            "up" -> listOf(cx,h*.8f,cx,h*.25f)
            "down" -> listOf(cx,h*.25f,cx,h*.8f)
            "left" -> listOf(w*.85f,h/2,w*.15f,h/2)
            "right" -> listOf(w*.15f,h/2,w*.85f,h/2)
            else -> return false
        }
        val path = Path().apply { moveTo(x1,y1); lineTo(x2,y2) }
        return dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path,0,350)).build(), null, null)
    }

    companion object {
        const val ACTION_BACK="joyride_back"
        const val ACTION_HOME="joyride_home"
        const val ACTION_NOTIFICATIONS="joyride_notifications"
        const val ACTION_QUICK_SETTINGS="joyride_quick_settings"
        @Volatile private var activeService: JoyrideControlsService? = null
        fun isEnabled() = activeService != null
        fun perform(action:String) = activeService?.performControl(action) ?: false
        fun readScreen() = activeService?.readScreen() ?: "Enable JARVIS accessibility service first."
        fun clickText(label:String) = activeService?.clickText(label) ?: false
        fun typeText(value:String) = activeService?.typeText(value) ?: false
        fun scroll(forward:Boolean) = activeService?.scroll(forward) ?: false
        fun swipe(direction:String) = activeService?.swipe(direction) ?: false
    }
}