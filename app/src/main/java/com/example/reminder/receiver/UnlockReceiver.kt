package com.example.reminder.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.reminder.data.AppDatabase
import com.example.reminder.ui.FullScreenReminderActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class UnlockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_USER_PRESENT) {
            val db = AppDatabase.getDatabase(context)
            CoroutineScope(Dispatchers.IO).launch {
                val reminder = db.reminderDao().getPendingAlert()
                    ?: db.reminderDao().getDueReminder(System.currentTimeMillis())

                if (reminder != null) {
                    val alertIntent = Intent(context, FullScreenReminderActivity::class.java).apply {
                        setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        putExtra("REMINDER_ID", reminder.id)
                        putExtra("REMINDER_TITLE", reminder.title)
                        putExtra("REMINDER_NOTES", reminder.notes)
                        putExtra("REMINDER_CATEGORY", reminder.category)
                        putExtra("REMINDER_REPEAT", reminder.repeatMode)
                    }
                    context.startActivity(alertIntent)
                }
            }
        }
    }
}
