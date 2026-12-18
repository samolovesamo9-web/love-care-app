package com.example.lovecare.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.lovecare.data.LoveDatabase
import com.example.lovecare.notifications.AlarmScheduler
import com.example.lovecare.notifications.ReminderReceiver

class RescheduleWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = LoveDatabase.getInstance(applicationContext)
        val now = System.currentTimeMillis()
        val reminders = db.reminderDao().getEnabledReminders()

        reminders.forEach { item ->
            val targetTime = if (item.triggerAtMillis > now) {
                item.triggerAtMillis
            } else {
                now + 60_000L
            }

            AlarmScheduler.scheduleExact(
                context = applicationContext,
                triggerAtMillis = targetTime,
                notifId = item.id,
                title = item.title,
                message = item.message,
                channelId = item.channelId.ifBlank { ReminderReceiver.CHANNEL_CARE }
            )
        }

        return Result.success()
    }
}
