package ai.jarvis.pro

import android.content.Context
import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.util.Log

class JarvisInCallService : InCallService() {
    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            CallActivity.notifyCallState(state)
            if (state == Call.STATE_ACTIVE) routeToSpeakerIfEnabled()
        }
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        activeCall = call
        call.registerCallback(callback)
        CallActivity.notifyCallState(call.state)
        if (call.state == Call.STATE_RINGING) {
            try {
                startActivity(Intent(this, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            } catch (e: Exception) {
                Log.e("JARVIS_CALL", "Could not open incoming call UI", e)
            }
        }
        if (call.state == Call.STATE_ACTIVE) routeToSpeakerIfEnabled()
        Log.i("JARVIS_CALL", "Call UI connected. No automatic answering or AI audio capture.")
    }

    private fun routeToSpeakerIfEnabled() {
        val enabled = getSharedPreferences("jarvis_call_assistant", Context.MODE_PRIVATE)
            .getBoolean("speaker_route_enabled", false)
        if (enabled) {
            try { setAudioRoute(CallAudioState.ROUTE_SPEAKER) }
            catch (error: Exception) { Log.w("JARVIS_CALL", "Speaker route failed", error) }
        }
    }

    override fun onCallRemoved(call: Call) {
        call.unregisterCallback(callback)
        if (activeCall === call) activeCall = null
        CallActivity.notifyCallState(Call.STATE_DISCONNECTED)
        super.onCallRemoved(call)
    }

    companion object {
        @Volatile var activeCall: Call? = null
            private set
        fun answer() { activeCall?.takeIf { it.state == Call.STATE_RINGING }?.answer(android.telecom.VideoProfile.STATE_AUDIO_ONLY) }
        fun reject() { activeCall?.takeIf { it.state == Call.STATE_RINGING }?.reject(false, null) }
        fun end() { activeCall?.disconnect() }
        fun speaker(enabled: Boolean) {
            val call = activeCall ?: return
            val service = call.details // Keep call state access on Telecom; route is applied by service.
            instance?.setAudioRoute(if (enabled) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_EARPIECE)
        }
        @Volatile private var instance: JarvisInCallService? = null
    }

    override fun onCreate() { super.onCreate(); instance = this }
    override fun onDestroy() { if (instance === this) instance = null; super.onDestroy() }
}
