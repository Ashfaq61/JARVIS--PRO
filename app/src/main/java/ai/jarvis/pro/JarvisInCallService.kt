package ai.jarvis.pro

import android.content.Context
import android.telecom.Call
import android.telecom.InCallService
import android.util.Log

/**
 * Manual opt-in call answering prototype.
 * Android's public InCallService API can answer/manage calls, but does not grant
 * third-party apps raw cellular call uplink/downlink audio for an AI conversation.
 */
class JarvisInCallService : InCallService() {
    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        val prefs = getSharedPreferences("jarvis_call_assistant", Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean("manual_ai_call_enabled", false)
        if (enabled && call.state == Call.STATE_RINGING) {
            // Explicitly enabled by the user in JARVIS settings.
            // This answers the call only; it does NOT pretend an AI voice conversation is available.
            call.answer(android.telecom.VideoProfile.STATE_AUDIO_ONLY)
            Log.i("JARVIS_CALL", "Call answered by manually enabled assistant mode; AI audio conversation unavailable on public cellular API.")
        }
    }
}
