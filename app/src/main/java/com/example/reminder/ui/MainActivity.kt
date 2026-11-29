package com.example.reminder.ui

import android.Manifest
import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.reminder.data.AppDatabase
import com.example.reminder.data.Reminder
import com.example.reminder.util.ReminderScheduler
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

data class ReminderThemeColors(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val cardBackground: Color,
    val cardCompletedBackground: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val border: Color,
    val primary: Color,
    val chipSelected: Color,
    val chipUnselected: Color,
    val chipUnselectedText: Color,
    val isDark: Boolean
)

val LightPalette = ReminderThemeColors(
    background = Color(0xFFF3F4F6),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE5E7EB),
    cardBackground = Color(0xFFFFFFFF),
    cardCompletedBackground = Color(0xFFF3F4F6),
    textPrimary = Color(0xFF111827),
    textSecondary = Color(0xFF4B5563),
    textMuted = Color(0xFF9CA3AF),
    border = Color(0xFFE5E7EB),
    primary = Color(0xFF2563EB),
    chipSelected = Color(0xFF2563EB),
    chipUnselected = Color(0xFFFFFFFF),
    chipUnselectedText = Color(0xFF374151),
    isDark = false
)

val DarkPalette = ReminderThemeColors(
    background = Color(0xFF0B0D13),
    surface = Color(0xFF13161F),
    surfaceVariant = Color(0xFF1E2330),
    cardBackground = Color(0xFF1E2330),
    cardCompletedBackground = Color(0xFF141722),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFD1D5DB),
    textMuted = Color(0xFF6B7280),
    border = Color(0xFF2E3547),
    primary = Color(0xFF3B82F6),
    chipSelected = Color(0xFF3B82F6),
    chipUnselected = Color(0xFF1E2330),
    chipUnselectedText = Color(0xFFD1D5DB),
    isDark = true
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkPermissions()
        setContent {
            // Default to Light Mode as requested, with instant toggle
            var isDarkMode by rememberSaveable { mutableStateOf(false) }
            val themeColors = if (isDarkMode) DarkPalette else LightPalette

            MaterialTheme(
                colorScheme = if (isDarkMode) {
                    darkColorScheme(
                        primary = themeColors.primary,
                        surface = themeColors.surface,
                        background = themeColors.background
                    )
                } else {
                    lightColorScheme(
                        primary = themeColors.primary,
                        surface = themeColors.surface,
                        background = themeColors.background
                    )
                }
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = themeColors.background
                ) {
                    ReminderApp(
                        context = this,
                        colors = themeColors,
                        isDarkMode = isDarkMode,
                        onToggleTheme = { isDarkMode = !isDarkMode }
                    )
                }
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
fun ReminderApp(
    context: Context,
    colors: ReminderThemeColors,
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit
) {
    val db = remember { AppDatabase.getDatabase(context) }
    val scope = rememberCoroutineScope()
    val allReminders by db.reminderDao().getAllReminders().collectAsState(initial = emptyList())
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf("All") }

    val filterOptions = listOf("All", "Active", "🎂 Birthdays", "❤️ Anniversaries", "✓ Done")

    val filteredReminders = remember(allReminders, selectedFilter) {
        when (selectedFilter) {
            "Active" -> allReminders.filter { !it.isCompleted }
            "🎂 Birthdays" -> allReminders.filter { it.category.contains("Birthday") }
            "❤️ Anniversaries" -> allReminders.filter { it.category.contains("Anniversary") }
            "✓ Done" -> allReminders.filter { it.isCompleted }
            else -> allReminders
        }
    }

    val activeCount = remember(allReminders) { allReminders.count { !it.isCompleted } }
    val birthdayCount = remember(allReminders) { allReminders.count { it.category.contains("Birthday") && !it.isCompleted } }

    Scaffold(
        containerColor = colors.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = colors.primary,
                contentColor = Color.White,
                shape = CircleShape,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Reminder", modifier = Modifier.size(28.dp))
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Samsung One UI Header with Light / Dark Mode Toggle
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Reminders",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = when {
                                activeCount == 0 -> "All caught up! No pending reminders"
                                birthdayCount > 0 -> "$activeCount active • $birthdayCount birthday coming up 🎂"
                                else -> "$activeCount active reminders"
                            },
                            fontSize = 14.sp,
                            color = colors.textSecondary
                        )
                    }

                    // Theme Toggle Button (Light ☀️ / Dark 🌙)
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier
                            .background(
                                color = if (colors.isDark) Color(0xFF1E2330) else Color(0xFFE5E7EB),
                                shape = CircleShape
                            )
                            .size(44.dp)
                    ) {
                        Icon(
                            imageVector = if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Toggle Theme",
                            tint = if (isDarkMode) Color(0xFFFBBF24) else Color(0xFF4F46E5),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Filter Chips Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filterOptions.forEach { filter ->
                        val isSelected = (selectedFilter == filter)
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter, fontSize = 13.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.chipSelected,
                                selectedLabelColor = Color.White,
                                containerColor = colors.chipUnselected,
                                labelColor = colors.chipUnselectedText
                            ),
                            border = if (!isSelected && !colors.isDark) BorderStroke(1.dp, colors.border) else null,
                            shape = RoundedCornerShape(20.dp)
                        )
                    }
                }
            }

            // Reminders List
            if (filteredReminders.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Event,
                            contentDescription = null,
                            tint = colors.textMuted.copy(alpha = 0.5f),
                            modifier = Modifier.size(64.dp)
                        )
                        Text(
                            text = if (selectedFilter == "All") "No reminders yet" else "No reminders in $selectedFilter",
                            color = colors.textSecondary,
                            fontSize = 16.sp
                        )
                        Button(
                            onClick = { showAddDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (colors.isDark) Color(0xFF1E2330) else Color(0xFFFFFFFF),
                                contentColor = colors.primary
                            ),
                            border = if (!colors.isDark) BorderStroke(1.dp, colors.border) else null,
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text("+ Add Birthday or Reminder", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredReminders, key = { it.id }) { reminder ->
                        ReminderCard(
                            reminder = reminder,
                            colors = colors,
                            onToggleComplete = {
                                scope.launch {
                                    val newStatus = !reminder.isCompleted
                                    val updated = reminder.copy(isCompleted = newStatus, isPendingAlert = false)
                                    db.reminderDao().update(updated)
                                    if (newStatus) {
                                        ReminderScheduler.cancel(context, reminder.id)
                                    } else {
                                        if (reminder.triggerTimeMillis > System.currentTimeMillis()) {
                                            ReminderScheduler.schedule(context, updated)
                                        }
                                    }
                                }
                            },
                            onDelete = {
                                scope.launch {
                                    ReminderScheduler.cancel(context, reminder.id)
                                    db.reminderDao().delete(reminder)
                                }
                            }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(76.dp))
                    }
                }
            }
        }

        if (showAddDialog) {
            AddReminderModal(
                context = context,
                colors = colors,
                onDismiss = { showAddDialog = false },
                onSave = { title, notes, category, repeatMode, triggerTimeMillis ->
                    scope.launch {
                        val newReminder = Reminder(
                            title = title,
                            notes = notes,
                            category = category,
                            repeatMode = repeatMode,
                            triggerTimeMillis = triggerTimeMillis
                        )
                        val id = db.reminderDao().insert(newReminder)
                        ReminderScheduler.schedule(context, newReminder.copy(id = id))
                    }
                    showAddDialog = false
                }
            )
        }
    }
}

@Composable
fun ReminderCard(
    reminder: Reminder,
    colors: ReminderThemeColors,
    onToggleComplete: () -> Unit,
    onDelete: () -> Unit
) {
    val isBirthday = reminder.category.contains("Birthday")
    val isAnniversary = reminder.category.contains("Anniversary")

    val accentColor = when {
        isBirthday -> Color(0xFFEC4899)
        isAnniversary -> Color(0xFFEF4444)
        reminder.category.contains("Medicine") -> Color(0xFF10B981)
        reminder.category.contains("Event") -> Color(0xFF3B82F6)
        else -> Color(0xFF6366F1)
    }

    val isOverdue = !reminder.isCompleted && reminder.triggerTimeMillis < System.currentTimeMillis()
    val formattedDate = remember(reminder.triggerTimeMillis) {
        SimpleDateFormat("EEE, MMM d, yyyy • h:mm a", Locale.getDefault()).format(Date(reminder.triggerTimeMillis))
    }

    val relativeText = remember(reminder.triggerTimeMillis) {
        val diff = reminder.triggerTimeMillis - System.currentTimeMillis()
        val days = (diff / (1000 * 60 * 60 * 24)).toInt()
        when {
            reminder.isCompleted -> "Completed"
            diff < 0 -> "Overdue"
            days == 0 -> "Today"
            days == 1 -> "Tomorrow"
            days in 2..30 -> "In $days days"
            else -> "Upcoming"
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (reminder.isCompleted) colors.cardCompletedBackground else colors.cardBackground
        ),
        border = if (!colors.isDark) BorderStroke(1.dp, colors.border) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = if (colors.isDark || reminder.isCompleted) 0.dp else 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Checkbox
            IconButton(onClick = onToggleComplete) {
                Icon(
                    imageVector = if (reminder.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = "Toggle Done",
                    tint = if (reminder.isCompleted) Color(0xFF22C55E) else colors.textMuted,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Main Info
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Category Badge
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (colors.isDark) accentColor.copy(alpha = 0.18f) else accentColor.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = reminder.category,
                            color = accentColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }

                    // Relative Badge (e.g. Today / In 3 days)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isOverdue) Color(0xFFEF4444).copy(alpha = 0.15f) else colors.surfaceVariant
                    ) {
                        Text(
                            text = relativeText,
                            color = if (isOverdue) Color(0xFFDC2626) else colors.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }

                    if (reminder.repeatMode != "None") {
                        Text(
                            text = "🔁 ${reminder.repeatMode}",
                            color = colors.textMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = reminder.title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (reminder.isCompleted) colors.textMuted else colors.textPrimary,
                    textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (reminder.notes.isNotEmpty()) {
                    Text(
                        text = reminder.notes,
                        fontSize = 13.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = formattedDate,
                    fontSize = 12.sp,
                    color = colors.textMuted
                )
            }

            // Delete action
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete",
                    tint = colors.textMuted.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun AddReminderModal(
    context: Context,
    colors: ReminderThemeColors,
    onDismiss: () -> Unit,
    onSave: (title: String, notes: String, category: String, repeatMode: String, triggerTimeMillis: Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("🎂 Birthday") }
    var repeatMode by remember { mutableStateOf("Yearly") }

    val calendar = remember {
        Calendar.getInstance().apply {
            add(Calendar.HOUR_OF_DAY, 1)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }
    }

    var selectedCalendar by remember { mutableStateOf(calendar) }

    val categories = listOf("🎂 Birthday", "❤️ Anniversary", "📅 Event", "💊 Medicine", "📝 Task", "⏰ General")

    val dateFormat = remember { SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault()) }
    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.surface,
            border = if (!colors.isDark) BorderStroke(1.dp, colors.border) else null,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(22.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Dialog Title
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "New Reminder",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = colors.textSecondary)
                    }
                }

                // Category Chips
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Category", fontSize = 13.sp, color = colors.textSecondary, fontWeight = FontWeight.Medium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            val isSelected = selectedCategory == cat
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) colors.primary else colors.surfaceVariant,
                                modifier = Modifier.clickable {
                                    selectedCategory = cat
                                    if (cat == "🎂 Birthday" || cat == "❤️ Anniversary") {
                                        repeatMode = "Yearly"
                                    }
                                }
                            ) {
                                Text(
                                    text = cat,
                                    fontSize = 12.sp,
                                    color = if (isSelected) Color.White else colors.textPrimary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                // Title Input
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (selectedCategory.contains("Birthday")) "Whose birthday? (e.g. Mom's Birthday)" else "Reminder Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.border,
                        focusedLabelColor = colors.primary,
                        unfocusedLabelColor = colors.textSecondary
                    )
                )

                // Notes Input
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Gift ideas (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.border,
                        focusedLabelColor = colors.primary,
                        unfocusedLabelColor = colors.textSecondary
                    )
                )

                // Date Picker Section
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Date", fontSize = 13.sp, color = colors.textSecondary, fontWeight = FontWeight.Medium)
                    
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surfaceVariant,
                        border = if (!colors.isDark) BorderStroke(1.dp, colors.border) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val current = selectedCalendar
                                DatePickerDialog(
                                    context,
                                    { _, year, month, dayOfMonth ->
                                        val newCal = Calendar.getInstance().apply {
                                            timeInMillis = selectedCalendar.timeInMillis
                                            set(Calendar.YEAR, year)
                                            set(Calendar.MONTH, month)
                                            set(Calendar.DAY_OF_MONTH, dayOfMonth)
                                        }
                                        selectedCalendar = newCal
                                    },
                                    current.get(Calendar.YEAR),
                                    current.get(Calendar.MONTH),
                                    current.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = colors.primary)
                                Text(
                                    text = dateFormat.format(Date(selectedCalendar.timeInMillis)),
                                    color = colors.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text("Change 📅", color = colors.primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    // Quick Date Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Today" to 0, "Tomorrow" to 1, "In 1 Week" to 7).forEach { (label, daysAhead) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.surfaceVariant.copy(alpha = 0.7f),
                                border = if (!colors.isDark) BorderStroke(1.dp, colors.border) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        val newCal = Calendar.getInstance().apply {
                                            timeInMillis = selectedCalendar.timeInMillis
                                            val now = Calendar.getInstance()
                                            set(Calendar.YEAR, now.get(Calendar.YEAR))
                                            set(Calendar.MONTH, now.get(Calendar.MONTH))
                                            set(Calendar.DAY_OF_MONTH, now.get(Calendar.DAY_OF_MONTH))
                                            add(Calendar.DAY_OF_MONTH, daysAhead)
                                        }
                                        selectedCalendar = newCal
                                    }
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    color = colors.textPrimary,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // Time Picker Section
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Time", fontSize = 13.sp, color = colors.textSecondary, fontWeight = FontWeight.Medium)
                    
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surfaceVariant,
                        border = if (!colors.isDark) BorderStroke(1.dp, colors.border) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val current = selectedCalendar
                                TimePickerDialog(
                                    context,
                                    { _, hourOfDay, minute ->
                                        val newCal = Calendar.getInstance().apply {
                                            timeInMillis = selectedCalendar.timeInMillis
                                            set(Calendar.HOUR_OF_DAY, hourOfDay)
                                            set(Calendar.MINUTE, minute)
                                            set(Calendar.SECOND, 0)
                                        }
                                        selectedCalendar = newCal
                                    },
                                    current.get(Calendar.HOUR_OF_DAY),
                                    current.get(Calendar.MINUTE),
                                    false
                                ).show()
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Schedule, contentDescription = null, tint = Color(0xFFEC4899))
                                Text(
                                    text = timeFormat.format(Date(selectedCalendar.timeInMillis)),
                                    color = colors.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text("Change ⏰", color = Color(0xFFEC4899), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    // Quick Time Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Morning (9 AM)" to 9, "Afternoon (1 PM)" to 13, "Night (8 PM)" to 20).forEach { (label, hour) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.surfaceVariant.copy(alpha = 0.7f),
                                border = if (!colors.isDark) BorderStroke(1.dp, colors.border) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        val newCal = Calendar.getInstance().apply {
                                            timeInMillis = selectedCalendar.timeInMillis
                                            set(Calendar.HOUR_OF_DAY, hour)
                                            set(Calendar.MINUTE, 0)
                                            set(Calendar.SECOND, 0)
                                        }
                                        selectedCalendar = newCal
                                    }
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 10.sp,
                                    color = colors.textPrimary,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // Repeat Mode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceVariant, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Repeat, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(20.dp))
                        Column {
                            Text("Repeat yearly", color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Great for Birthdays & Anniversaries", color = colors.textSecondary, fontSize = 11.sp)
                        }
                    }
                    Switch(
                        checked = (repeatMode == "Yearly"),
                        onCheckedChange = { isChecked ->
                            repeatMode = if (isChecked) "Yearly" else "None"
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFF10B981)
                        )
                    )
                }

                // Action Buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary),
                        border = BorderStroke(1.dp, colors.border)
                    ) {
                        Text("Cancel")
                    }

                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                onSave(
                                    title.trim(),
                                    notes.trim(),
                                    selectedCategory,
                                    repeatMode,
                                    selectedCalendar.timeInMillis
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                    ) {
                        Text("Save Reminder", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}
