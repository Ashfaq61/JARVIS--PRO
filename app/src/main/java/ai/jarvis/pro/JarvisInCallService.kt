package ai.jarvis.pro

import android.content.Context
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.util.Log

/**
 * Experimental, user-opted-in call audio routing helper.
 *
 * It deliberately does not auto-answer calls: callers must first hear an
 * AI disclosure and give consent. That consent flow and cellular-call audio
 * capture are not available through this prototype yet.
 */
class JarvisInCallService : InCallService() {
    private var activeCall: Call? = null
    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            if (state == Call.STATE_ACTIVE) {
                routeToSpeakerIfEnabled()
            }
        }
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        activeCall = call
        call.registerCallback(callback)
        // Never answer a ringing call automatically in this prototype.
        if (call.state == Call.STATE_ACTIVE) routeToSpeakerIfEnabled()
        Log.i("JARVIS_CALL", "Call observed. No auto-answer or AI conversation is started.")
    }

    private fun routeToSpeakerIfEnabled() {
        val enabled = getSharedPreferences("jarvis_call_assistant", Context.MODE_PRIVATE)
            .getBoolean("speaker_route_enabled", false)
        if (enabled) {
            try {
                setAudioRoute(CallAudioState.ROUTE_SPEAKER)
                Log.i("JARVIS_CALL", "Speaker route requested by user setting.")
            } catch (error: Exception) {
                Log.w("JARVIS_CALL", "Could not switch call to speaker.", error)
            }
        }
    }

    override fun onCallRemoved(call: Call) {
        call.unregisterCallback(callback)
        if (activeCall === call) activeCall = null
        super.onCallRemoved(call)
    }
}
