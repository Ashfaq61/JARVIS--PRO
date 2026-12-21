package ai.jarvis.pro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.json.JSONArray

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val raw = context.getSharedPreferences("jarvis_reminders", Context.MODE_PRIVATE)
            .getString("items", null) ?: return
        try {
            val items = JSONArray(raw)
            val now = System.currentTimeMillis()
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val id = item.optInt("id")
                val title = item.optString("title").ifBlank { "JARVIS reminder" }
                val triggerAt = item.optLong("triggerAt")
                if (triggerAt > now) ReminderReceiver.scheduleAt(context, id, title, triggerAt)
            }
        } catch (_: Exception) {
            // Invalid local reminder data is ignored; the app remains usable.
        }
    }
}
