package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.clock.AquaNotifier
import com.example.data.AlarmEntry
import com.example.data.UiState
import com.example.ui.theme.AquaAmber
import com.example.ui.theme.AquaCyan
import com.example.ui.theme.AquaMint
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.underwater.UnderwaterActionPill
import com.example.ui.underwater.UnderwaterCard
import com.example.viewmodel.ClockTimerState
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private enum class ClockTab(val label: String) {
    STOPWATCH("Stopwatch"),
    COUNTDOWN("Timer"),
    REST("Rest Timer"),
    ALARMS("Alarms")
}

private fun formatStopwatchMs(ms: Long): String {
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val centis = (ms % 1000L) / 10L
    return String.format("%02d:%02d.%02d", mins, secs, centis)
}

private fun formatCountdownMs(ms: Long): String {
    val totalSec = (ms + 999L) / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format("%02d:%02d", mins, secs)
}

@Composable
fun ClockScreen(
    clockState: ClockTimerState,
    alarmsState: UiState<List<AlarmEntry>>,
    onToggleStopwatch: () -> Unit,
    onLapStopwatch: () -> Unit,
    onResetStopwatch: () -> Unit,
    onSetCountdownSeconds: (Long) -> Unit,
    onToggleCountdown: () -> Unit,
    onResetCountdown: () -> Unit,
    onStartRestTimer: (Int, String) -> Unit,
    onStopRestTimer: () -> Unit,
    onSaveAlarm: (String?, String, Long, Long, Boolean, Boolean, Long) -> Unit,
    onToggleAlarm: (AlarmEntry) -> Unit,
    onDeleteAlarm: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(ClockTab.STOPWATCH) }
    var showAddAlarmDialog by remember { mutableStateOf(false) }

    var hasNotifPerm by remember { mutableStateOf(AquaNotifier.hasNotificationPermission(context)) }
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
    }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val clockTime = remember(nowMs) { LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) }
    val clockDate = remember(nowMs / 60_000L) { LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy")) }

    val alarms = (alarmsState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                Text(
                    text = "Clock & Timers",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(10.dp))
                // Digital Clock Card
                UnderwaterCard(
                    onClick = {},
                    testTag = "digital_clock_card",
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = clockTime,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = clockDate,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                    UnderwaterCard(
                        onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        testTag = "grant_notification_permission_card"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = AquaAmber)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Enable notifications for timer & alarm alerts",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            TextButton(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                Text("Enable")
                            }
                        }
                    }
                }
            }
        }

        // Mode Switcher Pills
        item {
            Row(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClockTab.entries.forEach { tab ->
                    UnderwaterActionPill(
                        label = tab.label,
                        selected = selectedTab == tab,
                        accentColor = AquaAmber,
                        testTag = "clock_tab_${tab.name.lowercase()}",
                        onClick = { selectedTab = tab },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        when (selectedTab) {
            ClockTab.STOPWATCH -> {
                item {
                    Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                        UnderwaterCard(modifier = Modifier.fillMaxWidth(), testTag = "stopwatch_card") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = formatStopwatchMs(clockState.stopwatchElapsedMs),
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    UnderwaterActionPill(
                                        label = if (clockState.stopwatchRunning) "Pause" else "Start",
                                        icon = if (clockState.stopwatchRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        selected = true,
                                        accentColor = AquaCyan,
                                        testTag = "stopwatch_toggle_button",
                                        onClick = onToggleStopwatch
                                    )
                                    UnderwaterActionPill(
                                        label = "Lap",
                                        icon = Icons.Rounded.Flag,
                                        testTag = "stopwatch_lap_button",
                                        onClick = onLapStopwatch
                                    )
                                    UnderwaterActionPill(
                                        label = "Reset",
                                        icon = Icons.Rounded.Refresh,
                                        testTag = "stopwatch_reset_button",
                                        onClick = onResetStopwatch
                                    )
                                }
                            }
                        }
                    }
                }
                itemsIndexed(clockState.stopwatchLapsMs) { index, lapMs ->
                    Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                        UnderwaterCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Lap ${clockState.stopwatchLapsMs.size - index}", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = formatStopwatchMs(lapMs),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            ClockTab.COUNTDOWN -> {
                item {
                    Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                        val progress = if (clockState.countdownTotalMs > 0L) {
                            (clockState.countdownRemainingMs.toFloat() / clockState.countdownTotalMs.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val arcColor = MaterialTheme.colorScheme.primary
                        val trackColor = MaterialTheme.colorScheme.surfaceVariant

                        UnderwaterCard(modifier = Modifier.fillMaxWidth(), testTag = "countdown_card") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier.size(170.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                                        drawArc(
                                            color = trackColor,
                                            startAngle = -90f,
                                            sweepAngle = 360f,
                                            useCenter = false,
                                            style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                                        )
                                        drawArc(
                                            color = arcColor,
                                            startAngle = -90f,
                                            sweepAngle = 360f * progress,
                                            useCenter = false,
                                            style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Rounded.HourglassBottom, contentDescription = null, tint = arcColor, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = formatCountdownMs(clockState.countdownRemainingMs),
                                            style = MaterialTheme.typography.headlineLarge.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(60L to "1m", 180L to "3m", 300L to "5m", 600L to "10m").forEach { (sec, label) ->
                                        UnderwaterActionPill(
                                            label = label,
                                            selected = clockState.countdownTotalMs == sec * 1000L,
                                            onClick = { onSetCountdownSeconds(sec) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    UnderwaterActionPill(
                                        label = if (clockState.countdownRunning) "Pause" else "Start",
                                        icon = if (clockState.countdownRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        selected = true,
                                        accentColor = AquaCyan,
                                        testTag = "countdown_toggle_button",
                                        onClick = onToggleCountdown
                                    )
                                    UnderwaterActionPill(
                                        label = "Reset",
                                        icon = Icons.Rounded.Refresh,
                                        testTag = "countdown_reset_button",
                                        onClick = onResetCountdown
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ClockTab.REST -> {
                item {
                    Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                        UnderwaterCard(modifier = Modifier.fillMaxWidth(), testTag = "rest_timer_card") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, tint = AquaMint, modifier = Modifier.size(28.dp))
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (clockState.restRunning) "${clockState.restRemainingSeconds}s" else "Ready",
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (clockState.restRunning) AquaMint else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (clockState.restRunning) clockState.restLabel else "Select a workout rest interval",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(30, 45, 60, 90, 120).forEach { sec ->
                                        UnderwaterActionPill(
                                            label = "${sec}s",
                                            selected = clockState.restRunning && clockState.restTotalSeconds == sec,
                                            accentColor = AquaMint,
                                            onClick = { onStartRestTimer(sec, "Workout Rest (${sec}s)") }
                                        )
                                    }
                                }
                                if (clockState.restRunning) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    UnderwaterActionPill(
                                        label = "Stop Rest",
                                        selected = true,
                                        accentColor = AquaAmber,
                                        onClick = onStopRestTimer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ClockTab.ALARMS -> {
                item {
                    Row(
                        modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Custom Alarms", style = MaterialTheme.typography.titleLarge)
                        UnderwaterActionPill(
                            label = "Add Alarm",
                            icon = Icons.Rounded.Add,
                            selected = true,
                            accentColor = AquaAmber,
                            testTag = "add_alarm_button",
                            onClick = { showAddAlarmDialog = true }
                        )
                    }
                }
                if (alarms.isEmpty()) {
                    item {
                        UnderwaterCard(
                            onClick = { showAddAlarmDialog = true },
                            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Alarm, contentDescription = null, tint = AquaAmber)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("No alarms set. Tap Add Alarm to schedule a wake-up or workout reminder.")
                            }
                        }
                    }
                } else {
                    itemsIndexed(alarms, key = { _, a -> a.id }) { _, alarm ->
                        UnderwaterCard(
                            onClick = { onToggleAlarm(alarm) },
                            testTag = "alarm_card_${alarm.id}",
                            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = String.format("%02d:%02d", alarm.hour, alarm.minute),
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (alarm.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = alarm.label.ifBlank { "My Fitness Life Alarm" } + if (alarm.vibrate) " • Vibrate" else "",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = alarm.enabled,
                                        onCheckedChange = { enabled ->
                                            onToggleAlarm(alarm)
                                            if (enabled) {
                                                AquaNotifier.scheduleAlarm(
                                                    context,
                                                    alarm.requestCode.toInt(),
                                                    alarm.hour.toInt(),
                                                    alarm.minute.toInt(),
                                                    alarm.label,
                                                    alarm.vibrate
                                                )
                                            } else {
                                                AquaNotifier.cancelAlarm(context, alarm.requestCode.toInt())
                                            }
                                        }
                                    )
                                    IconButton(
                                        onClick = {
                                            AquaNotifier.cancelAlarm(context, alarm.requestCode.toInt())
                                            onDeleteAlarm(alarm.id)
                                        }
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete alarm")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddAlarmDialog) {
        AddAlarmDialog(
            onDismiss = { showAddAlarmDialog = false },
            onConfirm = { label, hour, minute, vibrate ->
                val reqCode = ((System.currentTimeMillis() % 100000) + 2000).toLong()
                onSaveAlarm(null, label, hour.toLong(), minute.toLong(), true, vibrate, reqCode)
                AquaNotifier.scheduleAlarm(context, reqCode.toInt(), hour, minute, label, vibrate)
                showAddAlarmDialog = false
            }
        )
    }
}

@Composable
private fun AddAlarmDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, Int, Int, Boolean) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var hour by remember { mutableIntStateOf(7) }
    var minute by remember { mutableIntStateOf(0) }
    var vibrate by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Alarm") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        TextButton(onClick = { hour = (hour + 1) % 24 }) { Text("+") }
                        Text(
                            text = String.format("%02d", hour),
                            style = MaterialTheme.typography.headlineLarge.copy(fontFamily = JetBrainsMonoFontFamily)
                        )
                        TextButton(onClick = { hour = (hour + 23) % 24 }) { Text("-") }
                    }
                    Text(":", style = MaterialTheme.typography.headlineLarge)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        TextButton(onClick = { minute = (minute + 5) % 60 }) { Text("+5") }
                        Text(
                            text = String.format("%02d", minute),
                            style = MaterialTheme.typography.headlineLarge.copy(fontFamily = JetBrainsMonoFontFamily)
                        )
                        TextButton(onClick = { minute = (minute + 55) % 60 }) { Text("-5") }
                    }
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label") },
                    placeholder = { Text("e.g., Morning Mobility") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Vibrate on alarm")
                    Switch(checked = vibrate, onCheckedChange = { vibrate = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(label.ifBlank { "My Fitness Life Alarm" }, hour, minute, vibrate) }) {
                Text("Save Alarm")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
