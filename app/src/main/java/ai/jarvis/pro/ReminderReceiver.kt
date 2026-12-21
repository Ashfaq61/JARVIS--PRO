package ai.jarvis.pro

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_ID, 0)
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "JARVIS reminder" }
        // Remove a fired reminder from persistent storage so it is not restored on reboot.
        try {
            val prefs = context.getSharedPreferences("jarvis_reminders", Context.MODE_PRIVATE)
            val raw = prefs.getString("items", null)
            if (raw != null) {
                val source = org.json.JSONArray(raw)
                val remaining = org.json.JSONArray()
                for (i in 0 until source.length()) {
                    val item = source.optJSONObject(i) ?: continue
                    if (item.optInt("id") != id) remaining.put(item)
                }
                prefs.edit().putString("items", remaining.toString()).apply()
            }
        } catch (_: Exception) { }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "JARVIS reminders", NotificationManager.IMPORTANCE_HIGH))
        }
        val openApp = PendingIntent.getActivity(context, id, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("JARVIS Reminder")
            .setContentText(title)
            .setStyle(NotificationCompat.BigTextStyle().bigText(title))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()
        try { NotificationManagerCompat.from(context).notify(id, notification) } catch (_: SecurityException) { }
    }

    companion object {
        private const val CHANNEL_ID = "jarvis_reminders"
        private const val EXTRA_ID = "reminder_id"
        private const val EXTRA_TITLE = "reminder_title"

        fun schedule(context: Context, id: Int, title: String, delayMinutes: Int) {
            val intent = Intent(context, ReminderReceiver::class.java)
                .putExtra(EXTRA_ID, id).putExtra(EXTRA_TITLE, title)
            val pending = PendingIntent.getBroadcast(context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val triggerAt = System.currentTimeMillis() + delayMinutes.coerceIn(1, 525600) * 60_000L
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }

        fun scheduleAt(context: Context, id: Int, title: String, triggerAt: Long) {
            if (triggerAt <= System.currentTimeMillis()) return
            val intent = Intent(context, ReminderReceiver::class.java)
                .putExtra(EXTRA_ID, id).putExtra(EXTRA_TITLE, title)
            val pending = PendingIntent.getBroadcast(context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }

        fun cancel(context: Context, id: Int) {
            val intent = Intent(context, ReminderReceiver::class.java)
            val pending = PendingIntent.getBroadcast(context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
        }
    }
}
