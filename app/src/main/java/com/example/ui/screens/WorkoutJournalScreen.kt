package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.UiState
import com.example.data.UserSettings
import com.example.data.WorkoutExercise
import com.example.data.WorkoutSession
import com.example.ui.theme.AquaCyan
import com.example.ui.theme.AquaMint
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.underwater.LocalAquaSoundEngine
import com.example.ui.underwater.UnderwaterActionPill
import com.example.ui.underwater.UnderwaterCard
import com.example.ui.underwater.underwaterInteractive
import com.example.viewmodel.ClockTimerState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private fun formatWeight(weightKg: Double, useKg: Boolean): String {
    val value = if (useKg) weightKg else weightKg * 2.20462
    val unit = if (useKg) "kg" else "lbs"
    return if (value % 1.0 == 0.0) "${value.toInt()} $unit" else String.format("%.1f %s", value, unit)
}

private fun formatEpochDay(epochDay: Long): String {
    val today = LocalDate.now().toEpochDay()
    return when (epochDay) {
        today -> "Today"
        today - 1 -> "Yesterday"
        today + 1 -> "Tomorrow"
        else -> LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("EEE, MMM d"))
    }
}

@Composable
fun WorkoutJournalScreen(
    workoutsState: UiState<List<WorkoutSession>>,
    selectedWorkoutId: String?,
    exercisesState: UiState<List<WorkoutExercise>>,
    clockState: ClockTimerState,
    settings: UserSettings,
    onSelectWorkout: (String?) -> Unit,
    onCreateWorkout: (String, String, Long, Long, String) -> Unit,
    onToggleWorkoutCompleted: (WorkoutSession) -> Unit,
    onDeleteWorkout: (String) -> Unit,
    onSaveExercise: (String, String?, String, Long, Long, Double, Long, String, String, Long, Long) -> Unit,
    onStepExerciseSet: (String, WorkoutExercise) -> Unit,
    onDeleteExercise: (String, String) -> Unit,
    onStartRestTimer: (Int, String) -> Unit,
    onStopRestTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val workouts = (workoutsState as? UiState.Success)?.data.orEmpty()
    val selectedSession = workouts.firstOrNull { it.id == selectedWorkoutId }

    var showCreateWorkoutDialog by remember { mutableStateOf(false) }
    var editingExercise by remember { mutableStateOf<WorkoutExercise?>(null) }
    var showExerciseDialog by remember { mutableStateOf(false) }

    if (selectedSession != null) {
        BackHandler { onSelectWorkout(null) }
        WorkoutSessionDetailView(
            session = selectedSession,
            exercisesState = exercisesState,
            clockState = clockState,
            settings = settings,
            onBack = { onSelectWorkout(null) },
            onToggleCompleted = { onToggleWorkoutCompleted(selectedSession) },
            onAddExercise = {
                editingExercise = null
                showExerciseDialog = true
            },
            onEditExercise = { ex ->
                editingExercise = ex
                showExerciseDialog = true
            },
            onStepSet = { ex -> onStepExerciseSet(selectedSession.id, ex) },
            onDeleteExercise = { exId -> onDeleteExercise(selectedSession.id, exId) },
            onStartRestTimer = onStartRestTimer,
            onStopRestTimer = onStopRestTimer,
            modifier = modifier
        )
    } else {
        WorkoutSessionsListView(
            workoutsState = workoutsState,
            settings = settings,
            onSelectWorkout = { onSelectWorkout(it.id) },
            onToggleCompleted = onToggleWorkoutCompleted,
            onDeleteWorkout = onDeleteWorkout,
            onOpenCreateDialog = { showCreateWorkoutDialog = true },
            modifier = modifier
        )
    }

    if (showCreateWorkoutDialog) {
        CreateWorkoutDialog(
            onDismiss = { showCreateWorkoutDialog = false },
            onCreate = { title, focus, day, dur, notes ->
                onCreateWorkout(title, focus, day, dur, notes)
                showCreateWorkoutDialog = false
            }
        )
    }

    if (showExerciseDialog && selectedSession != null) {
        val currentExercises = (exercisesState as? UiState.Success)?.data.orEmpty()
        ExerciseEditorDialog(
            initial = editingExercise,
            useKg = settings.useKilograms,
            nextSortOrder = (currentExercises.maxOfOrNull { it.sortOrder } ?: -1L) + 1L,
            onDismiss = { showExerciseDialog = false },
            onSave = { name, sets, reps, weightKg, restSec, videoUrl, notes, completedSets, sortOrder ->
                onSaveExercise(
                    selectedSession.id,
                    editingExercise?.id,
                    name,
                    sets,
                    reps,
                    weightKg,
                    restSec,
                    videoUrl,
                    notes,
                    completedSets,
                    sortOrder
                )
                showExerciseDialog = false
            }
        )
    }
}

@Composable
private fun WorkoutSessionsListView(
    workoutsState: UiState<List<WorkoutSession>>,
    settings: UserSettings,
    onSelectWorkout: (WorkoutSession) -> Unit,
    onToggleCompleted: (WorkoutSession) -> Unit,
    onDeleteWorkout: (String) -> Unit,
    onOpenCreateDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Workout Journal",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Sessions, sets, reps, rest timers & progress",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                UnderwaterActionPill(
                    label = "New Session",
                    icon = Icons.Rounded.Add,
                    selected = true,
                    accentColor = AquaCyan,
                    testTag = "create_workout_button",
                    onClick = onOpenCreateDialog
                )
            }
        }

        when (workoutsState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    UnderwaterCard(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                        Text(
                            text = workoutsState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
            is UiState.Success -> {
                val sessions = workoutsState.data
                // Progress Chart Card
                item {
                    val completedCount = sessions.count { it.completed }
                    val totalVolume = sessions.sumOf { it.totalVolumeKg }
                    UnderwaterCard(
                        modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                        testTag = "workout_progress_card"
                    ) {
                        Text(
                            text = "Training Progress",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "${sessions.size}",
                                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = AquaCyan
                                )
                                Text("Sessions", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column {
                                Text(
                                    text = "$completedCount",
                                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = AquaMint
                                )
                                Text("Completed", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatWeight(totalVolume, settings.useKilograms),
                                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text("Total Volume", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        if (sessions.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            val recent = sessions.take(7).reversed()
                            val maxVol = (recent.maxOfOrNull { it.totalVolumeKg } ?: 1.0).coerceAtLeast(1.0)
                            val barColor = MaterialTheme.colorScheme.primary
                            val trackColor = MaterialTheme.colorScheme.surfaceVariant
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                            ) {
                                val slotWidth = size.width / recent.size.coerceAtLeast(1)
                                val barW = (slotWidth * 0.48f).coerceAtMost(36.dp.toPx())
                                recent.forEachIndexed { idx, s ->
                                    val x = idx * slotWidth + (slotWidth - barW) / 2f
                                    drawRoundRect(
                                        color = trackColor,
                                        topLeft = Offset(x, 0f),
                                        size = Size(barW, size.height),
                                        cornerRadius = CornerRadius(12f, 12f)
                                    )
                                    val ratio = (s.totalVolumeKg / maxVol).toFloat().coerceIn(0.12f, 1f)
                                    val barH = size.height * ratio
                                    drawRoundRect(
                                        color = barColor,
                                        topLeft = Offset(x, size.height - barH),
                                        size = Size(barW, barH),
                                        cornerRadius = CornerRadius(12f, 12f)
                                    )
                                }
                            }
                        }
                    }
                }

                if (sessions.isEmpty()) {
                    item {
                        UnderwaterCard(
                            onClick = onOpenCreateDialog,
                            testTag = "empty_workouts_card",
                            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FitnessCenter,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "No workout sessions yet",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Tap New Session to log exercises, weights, rest timers, and demo videos.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(sessions, key = { it.id }) { session ->
                        UnderwaterCard(
                            onClick = { onSelectWorkout(session) },
                            drownOnClick = true,
                            testTag = "workout_session_card_${session.id}",
                            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    IconButton(
                                        onClick = { onToggleCompleted(session) },
                                        modifier = Modifier.testTag("toggle_workout_${session.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (session.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = "Toggle completion",
                                            tint = if (session.completed) AquaMint else MaterialTheme.colorScheme.outline
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = session.title,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${formatEpochDay(session.dateEpochDay)} • ${session.focusArea.ifBlank { "General" }} • ${session.durationMinutes} min",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "${session.exerciseCount} exercises • ${formatWeight(session.totalVolumeKg, settings.useKilograms)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteWorkout(session.id) },
                                    modifier = Modifier.testTag("delete_workout_${session.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete session",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkoutSessionDetailView(
    session: WorkoutSession,
    exercisesState: UiState<List<WorkoutExercise>>,
    clockState: ClockTimerState,
    settings: UserSettings,
    onBack: () -> Unit,
    onToggleCompleted: () -> Unit,
    onAddExercise: () -> Unit,
    onEditExercise: (WorkoutExercise) -> Unit,
    onStepSet: (WorkoutExercise) -> Unit,
    onDeleteExercise: (String) -> Unit,
    onStartRestTimer: (Int, String) -> Unit,
    onStopRestTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current
    val soundEngine = LocalAquaSoundEngine.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(
                        onClick = {
                            soundEngine?.playDing()
                            onBack()
                        },
                        modifier = Modifier
                            .underwaterInteractive(testTag = "workout_detail_back_button")
                            .testTag("workout_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to sessions"
                        )
                    }
                    Column {
                        Text(
                            text = session.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${formatEpochDay(session.dateEpochDay)} • ${session.focusArea.ifBlank { "Training" }}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                UnderwaterActionPill(
                    label = "Exercise",
                    icon = Icons.Rounded.Add,
                    selected = true,
                    accentColor = AquaCyan,
                    testTag = "add_exercise_button",
                    onClick = onAddExercise
                )
            }
        }

        // Rest Timer Active Card
        if (clockState.restRunning) {
            item {
                UnderwaterCard(
                    modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
                    testTag = "active_rest_timer_card"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(clockState.restLabel, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${clockState.restRemainingSeconds}s remaining",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        TextButton(onClick = onStopRestTimer) {
                            Text("Skip Rest")
                        }
                    }
                }
            }
        }

        // Session Notes & Complete Card
        item {
            UnderwaterCard(
                onClick = onToggleCompleted,
                testTag = "session_status_card",
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (session.completed) "Session Completed" else "Session In Progress",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (session.completed) AquaMint else MaterialTheme.colorScheme.onSurface
                        )
                        if (session.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = session.notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = if (session.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = "Session status",
                        tint = if (session.completed) AquaMint else MaterialTheme.colorScheme.outline
                    )
                }
            }
        }

        when (exercisesState) {
            is UiState.Loading -> {
                item { CircularProgressIndicator() }
            }
            is UiState.Error -> {
                item {
                    UnderwaterCard(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                        Text(exercisesState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            is UiState.Success -> {
                val exercises = exercisesState.data
                if (exercises.isEmpty()) {
                    item {
                        UnderwaterCard(
                            onClick = onAddExercise,
                            testTag = "empty_exercises_card",
                            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()
                        ) {
                            Text("No exercises added yet", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Tap + Exercise to record sets, reps, weight, rest timer, video URL, and personal notes.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(exercises, key = { it.id }) { ex ->
                        UnderwaterCard(
                            onClick = { onEditExercise(ex) },
                            testTag = "exercise_card_${ex.id}",
                            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ex.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${ex.sets} sets × ${ex.reps} reps • ${formatWeight(ex.weightKg, settings.useKilograms)} • Rest ${ex.restSeconds}s",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Row {
                                    IconButton(onClick = { onEditExercise(ex) }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit exercise", modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(onClick = { onDeleteExercise(ex.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete exercise", modifier = Modifier.size(20.dp))
                                    }
                                }
                            }

                            if (ex.notes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = ex.notes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Interactive Set Progress Bubbles & Rest Launcher
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val count = ex.sets.toInt().coerceIn(1, 10)
                                    for (i in 1..count) {
                                        val done = i <= ex.completedSets
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (done) AquaMint.copy(alpha = 0.25f)
                                                    else MaterialTheme.colorScheme.surfaceVariant
                                                )
                                                .clickable { onStepSet(ex) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$i",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (done) AquaMint else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (ex.restSeconds > 0L) {
                                        UnderwaterActionPill(
                                            label = "${ex.restSeconds}s",
                                            icon = Icons.Rounded.Timer,
                                            onClick = { onStartRestTimer(ex.restSeconds.toInt(), "Rest: ${ex.name}") }
                                        )
                                    }
                                    if (ex.videoUrl.isNotBlank()) {
                                        UnderwaterActionPill(
                                            label = "Video",
                                            icon = Icons.Rounded.PlayCircleOutline,
                                            selected = true,
                                            onClick = {
                                                val safeUrl = if (ex.videoUrl.startsWith("http://") || ex.videoUrl.startsWith("https://")) {
                                                    ex.videoUrl
                                                } else {
                                                    "https://${ex.videoUrl}"
                                                }
                                                runCatching { uriHandler.openUri(safeUrl) }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateWorkoutDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, Long, Long, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var focusArea by remember { mutableStateOf("Push") }
    var durationStr by remember { mutableStateOf("45") }
    var notes by remember { mutableStateOf("") }
    var epochDay by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    val focuses = listOf("Push", "Pull", "Legs", "Full Body", "Cardio")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Workout Session") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Session Title") },
                    placeholder = { Text("e.g., Upper Body Strength") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("workout_title_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { epochDay -= 1 }) { Text("< Prev Day") }
                    Text(formatEpochDay(epochDay), style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { epochDay += 1 }) { Text("Next Day >") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    focuses.take(3).forEach { f ->
                        UnderwaterActionPill(
                            label = f,
                            selected = focusArea == f,
                            onClick = { focusArea = f },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = durationStr,
                    onValueChange = { durationStr = it.filter(Char::isDigit) },
                    label = { Text("Duration (minutes)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dur = durationStr.toLongOrNull() ?: 45L
                    onCreate(title.ifBlank { "$focusArea Session" }, focusArea, epochDay, dur, notes)
                },
                modifier = Modifier.testTag("confirm_create_workout")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ExerciseEditorDialog(
    initial: WorkoutExercise?,
    useKg: Boolean,
    nextSortOrder: Long,
    onDismiss: () -> Unit,
    onSave: (String, Long, Long, Double, Long, String, String, Long, Long) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var setsStr by remember { mutableStateOf((initial?.sets ?: 3L).toString()) }
    var repsStr by remember { mutableStateOf((initial?.reps ?: 10L).toString()) }
    val initialWeightDisplay = initial?.weightKg?.let { if (useKg) it else (it * 2.20462 * 10).roundToInt() / 10.0 } ?: 20.0
    var weightStr by remember { mutableStateOf(initialWeightDisplay.toString()) }
    var restStr by remember { mutableStateOf((initial?.restSeconds ?: 60L).toString()) }
    var videoUrl by remember { mutableStateOf(initial?.videoUrl ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Exercise" else "Edit Exercise") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Exercise Name") },
                    placeholder = { Text("e.g., Incline Dumbbell Press") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("exercise_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = setsStr,
                        onValueChange = { setsStr = it.filter(Char::isDigit) },
                        label = { Text("Sets") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = repsStr,
                        onValueChange = { repsStr = it.filter(Char::isDigit) },
                        label = { Text("Reps") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weightStr,
                        onValueChange = { weightStr = it },
                        label = { Text(if (useKg) "Weight (kg)" else "Weight (lbs)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = restStr,
                        onValueChange = { restStr = it.filter(Char::isDigit) },
                        label = { Text("Rest (sec)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = videoUrl,
                    onValueChange = { videoUrl = it },
                    label = { Text("Video URL (optional)") },
                    placeholder = { Text("https://youtube.com/...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Personal Notes") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sets = (setsStr.toLongOrNull() ?: 3L).coerceIn(1L, 50L)
                    val reps = (repsStr.toLongOrNull() ?: 10L).coerceIn(1L, 500L)
                    val enteredWeight = weightStr.toDoubleOrNull() ?: 0.0
                    val weightKg = if (useKg) enteredWeight else enteredWeight / 2.20462
                    val restSec = (restStr.toLongOrNull() ?: 60L).coerceIn(0L, 1800L)
                    onSave(
                        name.ifBlank { "Exercise" },
                        sets,
                        reps,
                        weightKg,
                        restSec,
                        videoUrl,
                        notes,
                        initial?.completedSets ?: 0L,
                        initial?.sortOrder ?: nextSortOrder
                    )
                },
                modifier = Modifier.testTag("save_exercise_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
