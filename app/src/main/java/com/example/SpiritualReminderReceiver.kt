package com.example

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import java.util.Calendar

class SpiritualReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == "android.intent.action.BOOT_COMPLETED") {
            // Re-schedule alarm on boot if user enabled it
            rescheduleFromStorage(context)
            return
        }

        // Show the beautiful notification
        showNotification(context)

        // Automatically schedule the next day's alarm
        scheduleNextDay(context)
    }

    private fun showNotification(context: Context) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "sanctuary_daily_reminders"

        // Create notification channel if OS >= Oreo (API 26)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Daily Grace Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Daily encouraging reminders to spend time in prayer and reflection."
                enableLights(true)
                lightColor = 0xFFFFF2AF.toInt() // Sanctuary golden glow
            }
            notificationManager.createNotificationChannel(channel)
        }

        // Beautiful curated lists of daily scriptures for the notification text
        val reminders = listOf(
            Pair("Be Still & Reflect", "Take a peaceful moment in the Sanctuary to restore your soul today."),
            Pair("Your Daily Bread Awaits", "\"Your word is a lamp to my feet and a light to my path.\" — Psalm 119:105"),
            Pair("Quiet Reflection", "\"Be still, and know that I am God.\" — Psalm 46:10. Step inside and pray."),
            Pair("Ask and Receive", "\"Ask, and it will be given to you; seek, and you will find.\" — Matthew 7:7"),
            Pair("Perfect Peace", "\"Thou wilt keep him in perfect peace, whose mind is stayed on thee.\" — Isaiah 26:3"),
            Pair("Daily Grace Devotional", "A new lesson and reflection has been prepared for you. Glory to God!")
        )

        val selected = reminders.random()

        // Open app when notification clicked
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info) // Standard system fallback icon
            .setContentTitle(selected.first)
            .setContentText(selected.second)
            .setStyle(NotificationCompat.BigTextStyle().bigText(selected.second))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setColor(0xFFE9C349.toInt()) // Gold accent theme color to match the sanctuary
            .build()

        notificationManager.notify(777, notification)
    }

    private fun scheduleNextDay(context: Context) {
        val prefs = context.getSharedPreferences("sanctuary_reminders_prefs", Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean("reminders_enabled", false)
        if (enabled) {
            val hour = prefs.getInt("reminder_hour", 8)
            val minute = prefs.getInt("reminder_minute", 0)
            scheduleDailyReminder(context, hour, minute)
        }
    }

    companion object {
        fun scheduleDailyReminder(context: Context, hour: Int, minute: Int) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager ?: return
            val pendingIntent = getPendingIntent(context)

            // Setup daily trigger calendar
            val calendar = Calendar.getInstance().apply {
                timeInMillis = System.currentTimeMillis()
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                
                // If time already passed today, shift to tomorrow
                if (timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }

            // Schedule the alarm
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    android.app.AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
            } else {
                alarmManager.set(
                    android.app.AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
            }

            // Save settings to SharedPreferences so we can survive reboots
            context.getSharedPreferences("sanctuary_reminders_prefs", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("reminders_enabled", true)
                .putInt("reminder_hour", hour)
                .putInt("reminder_minute", minute)
                .apply()
        }

        fun cancelReminder(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager ?: return
            alarmManager.cancel(getPendingIntent(context))

            context.getSharedPreferences("sanctuary_reminders_prefs", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("reminders_enabled", false)
                .apply()
        }

        fun triggerTestNotification(context: Context) {
            // Instantly summon a test notification
            val receiver = SpiritualReminderReceiver()
            receiver.showNotification(context)
        }

        private fun rescheduleFromStorage(context: Context) {
            val prefs = context.getSharedPreferences("sanctuary_reminders_prefs", Context.MODE_PRIVATE)
            val enabled = prefs.getBoolean("reminders_enabled", false)
            if (enabled) {
                val hour = prefs.getInt("reminder_hour", 8)
                val minute = prefs.getInt("reminder_minute", 0)
                scheduleDailyReminder(context, hour, minute)
            }
        }

        private fun getPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, SpiritualReminderReceiver::class.java)
            return PendingIntent.getBroadcast(
                context,
                111,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
