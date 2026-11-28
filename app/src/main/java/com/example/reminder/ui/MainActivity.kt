package com.example.reminder.ui

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.reminder.data.AppDatabase
import com.example.reminder.data.Reminder
import com.example.reminder.util.ReminderScheduler
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkPermissions()
        setContent {
            MaterialTheme {
                ReminderApp(this)
            }
        }
    }

    private fun checkPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            startActivity(intent)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                startActivity(intent)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderApp(context: Context) {
    val db = remember { AppDatabase.getDatabase(context) }
    val scope = rememberCoroutineScope()
    val reminders by db.reminderDao().getActiveReminders().collectAsState(initial = emptyList())
    var showDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Samsung Reminders") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add")
            }
        }
    ) { padding ->
        if (reminders.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("No upcoming reminders. Tap + to create one!")
            }
        } else {
            LazyColumn(modifier = Modifier.padding(padding)) {
                items(reminders, key = { it.id }) { reminder ->
                    ListItem(
                        headlineContent = { Text(reminder.title) },
                        supportingContent = {
                            val formattedTime = SimpleDateFormat("EEE, MMM d, h:mm a", Locale.getDefault())
                                .format(Date(reminder.triggerTimeMillis))
                            Text("$formattedTime\n${reminder.notes}".trim())
                        },
                        trailingContent = {
                            IconButton(onClick = {
                                scope.launch {
                                    ReminderScheduler.cancel(context, reminder.id)
                                    db.reminderDao().delete(reminder)
                                }
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Gray)
                            }
                        }
                    )
                    HorizontalDivider()
                }
            }
        }

        if (showDialog) {
            AddReminderDialog(
                onDismiss = { showDialog = false },
                onConfirm = { title, notes, delayMinutes ->
                    val triggerTime = System.currentTimeMillis() + (delayMinutes * 60 * 1000L)
                    scope.launch {
                        val newReminder = Reminder(title = title, notes = notes, triggerTimeMillis = triggerTime)
                        val id = db.reminderDao().insert(newReminder)
                        ReminderScheduler.schedule(context, newReminder.copy(id = id))
                    }
                    showDialog = false
                }
            )
        }
    }
}

@Composable
fun AddReminderDialog(onDismiss: () -> Unit, onConfirm: (String, String, Int) -> Unit) {
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
                OutlinedTextField(value = minutes, onValueChange = { minutes = it }, label = { Text("Minutes from now") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isNotBlank()) {
                    onConfirm(title, notes, minutes.toIntOrNull() ?: 1)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
