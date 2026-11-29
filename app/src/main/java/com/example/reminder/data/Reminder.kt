package com.example.reminder.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val notes: String = "",
    val triggerTimeMillis: Long,
    val category: String = "General ⏰", // "Birthday 🎂", "Anniversary ❤️", "Event 📅", "Task 📝", "Medicine 💊", "General ⏰"
    val repeatMode: String = "None", // "None", "Yearly", "Monthly", "Weekly", "Daily"
    val isPendingAlert: Boolean = false,
    val isCompleted: Boolean = false
)
