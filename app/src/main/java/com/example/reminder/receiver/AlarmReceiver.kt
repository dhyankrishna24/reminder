package com.example.reminder.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.reminder.data.AppDatabase
import com.example.reminder.service.ReminderAlertService
import com.example.reminder.ui.FullScreenReminderActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra("REMINDER_ID", -1L)
        val title = intent.getStringExtra("REMINDER_TITLE") ?: "Reminder"
        val notes = intent.getStringExtra("REMINDER_NOTES") ?: ""
        val category = intent.getStringExtra("REMINDER_CATEGORY") ?: "General ⏰"
        val repeatMode = intent.getStringExtra("REMINDER_REPEAT") ?: "None"

        val db = AppDatabase.getDatabase(context)
        CoroutineScope(Dispatchers.IO).launch {
            val reminder = db.reminderDao().getReminderById(reminderId)
            if (reminder != null) {
                db.reminderDao().update(reminder.copy(isPendingAlert = true))
            }
        }

        val serviceIntent = Intent(context, ReminderAlertService::class.java).apply {
            putExtra("REMINDER_ID", reminderId)
            putExtra("REMINDER_TITLE", title)
            putExtra("REMINDER_NOTES", notes)
            putExtra("REMINDER_CATEGORY", category)
            putExtra("REMINDER_REPEAT", repeatMode)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }

        val alertIntent = Intent(context, FullScreenReminderActivity::class.java).apply {
            setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_NO_USER_ACTION
            )
            putExtra("REMINDER_ID", reminderId)
            putExtra("REMINDER_TITLE", title)
            putExtra("REMINDER_NOTES", notes)
            putExtra("REMINDER_CATEGORY", category)
            putExtra("REMINDER_REPEAT", repeatMode)
        }
        context.startActivity(alertIntent)
    }
}
