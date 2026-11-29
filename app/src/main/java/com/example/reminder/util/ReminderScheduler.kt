package com.example.reminder.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.reminder.data.Reminder
import com.example.reminder.receiver.AlarmReceiver
import java.util.Calendar

object ReminderScheduler {
    fun schedule(context: Context, reminder: Reminder) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("REMINDER_ID", reminder.id)
            putExtra("REMINDER_TITLE", reminder.title)
            putExtra("REMINDER_NOTES", reminder.notes)
            putExtra("REMINDER_CATEGORY", reminder.category)
            putExtra("REMINDER_REPEAT", reminder.repeatMode)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reminder.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                reminder.triggerTimeMillis,
                pendingIntent
            )
        } else {
            alarmManager.setExact(
                AlarmManager.RTC_WAKEUP,
                reminder.triggerTimeMillis,
                pendingIntent
            )
        }
    }

    fun calculateNextOccurrence(triggerTime: Long, repeatMode: String): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = triggerTime }
        when (repeatMode) {
            "Yearly" -> cal.add(Calendar.YEAR, 1)
            "Monthly" -> cal.add(Calendar.MONTH, 1)
            "Weekly" -> cal.add(Calendar.WEEK_OF_YEAR, 1)
            "Daily" -> cal.add(Calendar.DAY_OF_YEAR, 1)
            else -> return triggerTime
        }
        return cal.timeInMillis
    }

    fun cancel(context: Context, reminderId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            reminderId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
        }
    }
}
