package com.example.reminder.ui

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.reminder.data.AppDatabase
import com.example.reminder.data.Reminder
import com.example.reminder.service.ReminderAlertService
import com.example.reminder.util.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class FullScreenReminderActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setupLockScreenFlags()

        val reminderId = intent.getLongExtra("REMINDER_ID", -1L)
        val title = intent.getStringExtra("REMINDER_TITLE") ?: "Reminder"
        val notes = intent.getStringExtra("REMINDER_NOTES") ?: ""
        val category = intent.getStringExtra("REMINDER_CATEGORY") ?: "General ⏰"
        val repeatMode = intent.getStringExtra("REMINDER_REPEAT") ?: "None"

        setContent {
            SamsungReminderAlertUI(
                title = title,
                notes = notes,
                category = category,
                repeatMode = repeatMode,
                onDismiss = {
                    stopAlertService()
                    handleDismissOrComplete(reminderId, title, notes, category, repeatMode)
                    finish()
                },
                onSnooze = { minutes ->
                    stopAlertService()
                    snoozeReminder(reminderId, title, notes, category, repeatMode, minutes)
                    finish()
                }
            )
        }
    }

    private fun setupLockScreenFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            keyguardManager.requestDismissKeyguard(this, null)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
    }

    private fun stopAlertService() {
        val serviceIntent = Intent(this, ReminderAlertService::class.java)
        stopService(serviceIntent)
    }

    private fun handleDismissOrComplete(
        id: Long,
        title: String,
        notes: String,
        category: String,
        repeatMode: String
    ) {
        val db = AppDatabase.getDatabase(this)
        CoroutineScope(Dispatchers.IO).launch {
            val reminder = db.reminderDao().getReminderById(id)
            if (reminder != null) {
                if (repeatMode != "None") {
                    val nextTime = ReminderScheduler.calculateNextOccurrence(
                        reminder.triggerTimeMillis,
                        repeatMode
                    )
                    val nextReminder = reminder.copy(
                        triggerTimeMillis = nextTime,
                        isPendingAlert = false,
                        isCompleted = false
                    )
                    db.reminderDao().update(nextReminder)
                    ReminderScheduler.schedule(applicationContext, nextReminder)
                } else {
                    db.reminderDao().update(reminder.copy(isPendingAlert = false, isCompleted = true))
                }
            }
        }
    }

    private fun snoozeReminder(
        id: Long,
        title: String,
        notes: String,
        category: String,
        repeatMode: String,
        minutes: Int
    ) {
        val newTime = System.currentTimeMillis() + (minutes * 60 * 1000L)
        val db = AppDatabase.getDatabase(this)
        CoroutineScope(Dispatchers.IO).launch {
            val updated = Reminder(
                id = if (id > 0) id else 0,
                title = title,
                notes = notes,
                category = category,
                repeatMode = repeatMode,
                triggerTimeMillis = newTime,
                isPendingAlert = false,
                isCompleted = false
            )
            db.reminderDao().update(updated)
            ReminderScheduler.schedule(applicationContext, updated)
        }
    }
}

@Composable
fun SamsungReminderAlertUI(
    title: String,
    notes: String,
    category: String,
    repeatMode: String,
    onDismiss: () -> Unit,
    onSnooze: (Int) -> Unit
) {
    val isBirthday = category.contains("Birthday")
    val isAnniversary = category.contains("Anniversary")

    val infiniteTransition = rememberInfiniteTransition(label = "gentlePulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    val currentTime = remember {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
    }
    val currentDate = remember {
        SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(Date())
    }

    val primaryColor = when {
        isBirthday -> Color(0xFFEC4899)
        isAnniversary -> Color(0xFFEF4444)
        category.contains("Medicine") -> Color(0xFF10B981)
        category.contains("Event") -> Color(0xFF3B82F6)
        else -> Color(0xFF2563EB)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF0F1117)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header: Category Pill & Current Date/Time
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Silent Badge
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsOff,
                            contentDescription = "Silent",
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Silent Reminder • Opened on Unlock",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 12.sp
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = primaryColor.copy(alpha = 0.2f),
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    Text(
                        text = if (isBirthday) "🎂 Birthday Celebration" else category,
                        color = primaryColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                Text(
                    text = currentTime,
                    color = Color.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = currentDate,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 15.sp
                )

                Spacer(modifier = Modifier.height(28.dp))

                Box(
                    modifier = Modifier
                        .size(90.dp)
                        .scale(pulseScale)
                        .background(primaryColor.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    val icon = when {
                        isBirthday -> Icons.Default.Cake
                        isAnniversary -> Icons.Default.Favorite
                        category.contains("Event") -> Icons.Default.Event
                        else -> Icons.Default.NotificationsActive
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = "Reminder Icon",
                        tint = primaryColor,
                        modifier = Modifier.size(50.dp)
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF1E222D)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isBirthday) {
                        Text(
                            text = "🎉 Today is their special day!",
                            color = primaryColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    if (notes.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = notes,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 16.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                    if (repeatMode != "None") {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.08f)
                        ) {
                            Text(
                                text = "🔁 Repeats $repeatMode",
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp),
                    shape = RoundedCornerShape(30.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E))
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (repeatMode != "None") "Done (Schedule Next Year)" else "Mark Done / Dismiss",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSnooze(15) },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Icon(Icons.Default.Snooze, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Snooze 15m", fontSize = 14.sp)
                    }

                    OutlinedButton(
                        onClick = { onSnooze(60) },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Icon(Icons.Default.Snooze, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Snooze 1h", fontSize = 14.sp)
                    }
                }
            }
        }
    }
}
