package com.example.lovecare.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.lovecare.MainActivity
import com.example.lovecare.R

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title") ?: "تذكير الاهتمام"
        val message = intent.getStringExtra("message") ?: "هل اتصلت أو أرسلت رسالة اليوم؟"
        val channelId = intent.getStringExtra("channel_id") ?: CHANNEL_CARE
        val notifId = intent.getIntExtra("notif_id", 1001)

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                when (channelId) {
                    CHANNEL_LOVE -> context.getString(R.string.notif_channel_love)
                    CHANNEL_EVENTS -> context.getString(R.string.notif_channel_events)
                    else -> context.getString(R.string.notif_channel_care)
                },
                NotificationManager.IMPORTANCE_HIGH
            )
            manager.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(notifId, notification)
    }

    companion object {
        const val CHANNEL_CARE = "care_channel"
        const val CHANNEL_LOVE = "love_channel"
        const val CHANNEL_EVENTS = "events_channel"
    }
}
