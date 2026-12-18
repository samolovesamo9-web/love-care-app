package com.example.lovecare.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.lovecare.data.LoveDatabase
import com.example.lovecare.notifications.AlarmScheduler

class RescheduleWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = LoveDatabase.getInstance(applicationContext)
        val pending = db.reminderDao().getPending()
        val now = System.currentTimeMillis()
        pending.filter { it.triggerAtMillis > now }.forEach { item ->
            AlarmScheduler.schedule(
                context = applicationContext,
                id = item.id,
                title = item.title,
                triggerAtMillis = item.triggerAtMillis
            )
        }
        return Result.success()
    }
}
