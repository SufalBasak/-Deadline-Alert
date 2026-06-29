package com.example.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TaskAlarmReceiver : BroadcastReceiver() {
    companion object {
        private const val TAG = "TaskAlarmReceiver"
        private const val CHANNEL_ID = "task_deadlines_channel"
    }

    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "Received broadcast with action: ${intent.action}")

        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = AppDatabase.getDatabase(context)
                    val pendingTasks = db.taskDao().getPendingTasksSync()
                    Log.d(TAG, "Boot received: Rescheduling ${pendingTasks.size} tasks")
                    for (task in pendingTasks) {
                        AlarmScheduler.scheduleAlarm(context, task)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error rescheduling tasks after boot", e)
                } finally {
                    pendingResult.finish()
                }
            }
        } else if (intent.action == "com.example.ACTION_TASK_DEADLINE") {
            val taskId = intent.getIntExtra("TASK_ID", -1)
            val taskTitle = intent.getStringExtra("TASK_TITLE") ?: "Task Deadline"
            val taskDesc = intent.getStringExtra("TASK_DESC") ?: "Your task deadline is here!"

            Log.d(TAG, "Displaying notification for task $taskId: $taskTitle")
            showNotification(context, taskId, taskTitle, taskDesc)
        }
    }

    private fun showNotification(context: Context, taskId: Int, title: String, description: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Create Channel if Android 8.0+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Task Deadlines",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                this.description = "Notifications for upcoming task deadlines"
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        // Tap action: open MainActivity
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            taskId,
            openIntent,
            flags
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(description)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(taskId, notification)
    }
}
