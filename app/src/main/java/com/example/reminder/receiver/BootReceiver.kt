package com.example.reminder.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.reminder.data.AppDatabase
import com.example.reminder.util.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val db = AppDatabase.getDatabase(context)
            CoroutineScope(Dispatchers.IO).launch {
                val reminders = db.reminderDao().getActiveReminders().first()
                for (reminder in reminders) {
                    if (reminder.triggerTimeMillis > System.currentTimeMillis()) {
                        ReminderScheduler.schedule(context, reminder)
                    }
                }
            }
        }
    }
}
