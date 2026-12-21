package ai.jarvis.pro

import android.app.Activity
import android.os.Bundle
import android.telecom.Call
import android.content.Intent
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class CallActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var disclosure: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        render()
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 36, 28, 36)
            setBackgroundColor(Color.rgb(5, 9, 20))
        }
        val title = TextView(this).apply {
            text = "JARVIS PRO CALL"
            textSize = 24f
            setTextColor(Color.CYAN)
            gravity = Gravity.CENTER
        }
        status = TextView(this).apply {
            text = if (JarvisInCallService.activeCall?.state == Call.STATE_RINGING) "Incoming call" else "Call controls"
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 18)
        }
        disclosure = TextView(this).apply {
            text = "AI assistant is OFF. If you choose to use AI during this call, first tell the caller that an AI assistant will listen and respond. Start no AI conversation unless the caller clearly agrees."
            textSize = 15f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 24)
        }
        root.addView(title)
        root.addView(status)
        root.addView(disclosure)
        root.addView(actionButton("Answer call (AI off)") { JarvisInCallService.answer(); updateState() })
        root.addView(actionButton("Reject call") { JarvisInCallService.reject(); finish() })
        root.addView(actionButton("Speaker on") { JarvisInCallService.speaker(true) })
        root.addView(actionButton("Speaker off") { JarvisInCallService.speaker(false) })
        root.addView(actionButton("End call") { JarvisInCallService.end(); finish() })
        setContentView(root)
        updateState()
    }

    private fun actionButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { action() }
        }

    private fun updateState() {
        val state = JarvisInCallService.activeCall?.state
        status.text = when (state) {
            Call.STATE_RINGING -> "Incoming call"
            Call.STATE_ACTIVE -> "Call connected — AI remains OFF"
            Call.STATE_HOLDING -> "Call on hold"
            Call.STATE_DISCONNECTED -> "Call ended"
            else -> "Call controls"
        }
        if (state == Call.STATE_DISCONNECTED || state == null) {
            status.postDelayed({ if (!isFinishing) finish() }, 1200)
        }
    }

    companion object {
        @Volatile private var current: CallActivity? = null
        fun notifyCallState(state: Int) {
            current?.runOnUiThread {
                current?.status?.text = when (state) {
                    Call.STATE_RINGING -> "Incoming call"
                    Call.STATE_ACTIVE -> "Call connected — AI remains OFF"
                    Call.STATE_HOLDING -> "Call on hold"
                    else -> "Call ended"
                }
            }
        }
    }

    override fun onResume() { super.onResume(); current = this; updateState() }
    override fun onPause() { if (current === this) current = null; super.onPause() }
}
