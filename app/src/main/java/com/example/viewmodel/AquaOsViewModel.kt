package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AlarmEntry
import com.example.data.AquaRepository
import com.example.data.MealEntry
import com.example.data.MealSlot
import com.example.data.NoteCategory
import com.example.data.NoteEntry
import com.example.data.ProSheet
import com.example.data.ProSheetRow
import com.example.data.UiState
import com.example.data.WorkoutExercise
import com.example.data.WorkoutSession
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ClockTimerState(
    val stopwatchRunning: Boolean = false,
    val stopwatchElapsedMs: Long = 0L,
    val stopwatchLapsMs: List<Long> = emptyList(),
    val countdownTotalMs: Long = 60_000L,
    val countdownRemainingMs: Long = 60_000L,
    val countdownRunning: Boolean = false,
    val restLabel: String = "Rest Timer",
    val restTotalSeconds: Int = 60,
    val restRemainingSeconds: Int = 0,
    val restRunning: Boolean = false
)

sealed interface TimerEvent {
    data class CountdownFinished(val label: String) : TimerEvent
    data class RestTimerFinished(val label: String) : TimerEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class AquaOsViewModel(
    private val repository: AquaRepository,
    val currentUserId: String
) : ViewModel() {

    private val _selectedWorkoutId = MutableStateFlow<String?>(null)
    val selectedWorkoutId: StateFlow<String?> = _selectedWorkoutId.asStateFlow()

    private val _selectedProSheetId = MutableStateFlow<String?>(null)
    val selectedProSheetId: StateFlow<String?> = _selectedProSheetId.asStateFlow()

    private val _feedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedbackMessages: SharedFlow<String> = _feedbackMessages.asSharedFlow()

    private val _timerEvents = MutableSharedFlow<TimerEvent>(extraBufferCapacity = 4)
    val timerEvents: SharedFlow<TimerEvent> = _timerEvents.asSharedFlow()

    private val _clockState = MutableStateFlow(ClockTimerState())
    val clockState: StateFlow<ClockTimerState> = _clockState.asStateFlow()

    private var stopwatchJob: Job? = null
    private var countdownJob: Job? = null
    private var restJob: Job? = null

    private fun <T> Flow<List<T>>.toUiStateFlow(tagName: String): StateFlow<UiState<List<T>>> =
        this.map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $tagName", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $tagName"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val workoutsState: StateFlow<UiState<List<WorkoutSession>>> =
        repository.observeWorkouts(currentUserId).toUiStateFlow("workouts")

    val selectedWorkoutExercisesState: StateFlow<UiState<List<WorkoutExercise>>> =
        _selectedWorkoutId.flatMapLatest { workoutId ->
            if (workoutId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                repository.observeExercises(currentUserId, workoutId)
            }
        }.toUiStateFlow("exercises")

    val mealsState: StateFlow<UiState<List<MealEntry>>> =
        repository.observeMeals(currentUserId).toUiStateFlow("meals")

    val notesState: StateFlow<UiState<List<NoteEntry>>> =
        repository.observeNotes(currentUserId).toUiStateFlow("notes")

    val alarmsState: StateFlow<UiState<List<AlarmEntry>>> =
        repository.observeAlarms(currentUserId).toUiStateFlow("alarms")

    val proSheetsState: StateFlow<UiState<List<ProSheet>>> =
        repository.observeProSheets(currentUserId).toUiStateFlow("proSheets")

    val selectedProRowsState: StateFlow<UiState<List<ProSheetRow>>> =
        _selectedProSheetId.flatMapLatest { sheetId ->
            if (sheetId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                repository.observeProRows(currentUserId, sheetId)
            }
        }.toUiStateFlow("proRows")

    fun selectWorkout(workoutId: String?) {
        _selectedWorkoutId.value = workoutId
    }

    fun selectProSheet(sheetId: String?) {
        _selectedProSheetId.value = sheetId
    }

    private fun emitResultFeedback(result: Result<*>, successMessage: String? = null) {
        result.onSuccess {
            if (!successMessage.isNullOrBlank()) {
                _feedbackMessages.tryEmit(successMessage)
            }
        }.onFailure { err ->
            _feedbackMessages.tryEmit(err.localizedMessage ?: "Operation failed")
        }
    }

    // --- WORKOUT ACTIONS ---

    fun createWorkout(
        title: String,
        focusArea: String,
        dateEpochDay: Long,
        durationMinutes: Long,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repository.createWorkout(title, focusArea, dateEpochDay, durationMinutes, notes)
            res.onSuccess { newId ->
                _selectedWorkoutId.value = newId
                _feedbackMessages.tryEmit("Workout session created")
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.localizedMessage ?: "Failed to create workout")
            }
        }
    }

    fun toggleWorkoutCompleted(workout: WorkoutSession) {
        viewModelScope.launch {
            val res = repository.updateWorkoutCompletion(workout.id, !workout.completed)
            emitResultFeedback(res)
        }
    }

    fun deleteWorkout(workoutId: String) {
        viewModelScope.launch {
            if (_selectedWorkoutId.value == workoutId) {
                _selectedWorkoutId.value = null
            }
            val res = repository.deleteWorkout(workoutId)
            emitResultFeedback(res, "Workout deleted")
        }
    }

    fun saveExercise(
        workoutId: String,
        exerciseId: String?,
        name: String,
        sets: Long,
        reps: Long,
        weightKg: Double,
        restSeconds: Long,
        videoUrl: String,
        notes: String,
        completedSets: Long,
        sortOrder: Long
    ) {
        viewModelScope.launch {
            val res = repository.saveExercise(
                workoutId = workoutId,
                exerciseId = exerciseId,
                name = name,
                sets = sets,
                reps = reps,
                weightKg = weightKg,
                restSeconds = restSeconds,
                videoUrl = videoUrl,
                notes = notes,
                completedSets = completedSets,
                sortOrder = sortOrder
            )
            emitResultFeedback(res, if (exerciseId == null) "Exercise added" else "Exercise updated")
        }
    }

    fun stepExerciseCompletedSet(workoutId: String, exercise: WorkoutExercise) {
        viewModelScope.launch {
            val res = repository.incrementCompletedSets(workoutId, exercise)
            emitResultFeedback(res)
            if (res.isSuccess && exercise.restSeconds > 0L && exercise.completedSets < exercise.sets) {
                startRestTimer(exercise.restSeconds.toInt(), "Rest: ${exercise.name}")
            }
        }
    }

    fun deleteExercise(workoutId: String, exerciseId: String) {
        viewModelScope.launch {
            val res = repository.deleteExercise(workoutId, exerciseId)
            emitResultFeedback(res, "Exercise removed")
        }
    }

    // --- MEAL ACTIONS ---

    fun saveMeal(
        mealId: String?,
        name: String,
        description: String,
        slot: MealSlot,
        dateEpochDay: Long,
        calories: Long,
        proteinGrams: Double,
        carbsGrams: Double,
        fatGrams: Double,
        completed: Boolean
    ) {
        viewModelScope.launch {
            val res = repository.saveMeal(
                mealId, name, description, slot, dateEpochDay,
                calories, proteinGrams, carbsGrams, fatGrams, completed
            )
            emitResultFeedback(res, if (mealId == null) "Meal added" else "Meal updated")
        }
    }

    fun toggleMealCompleted(meal: MealEntry) {
        viewModelScope.launch {
            val res = repository.toggleMealCompleted(meal.id, !meal.completed)
            emitResultFeedback(res)
        }
    }

    fun deleteMeal(mealId: String) {
        viewModelScope.launch {
            val res = repository.deleteMeal(mealId)
            emitResultFeedback(res, "Meal deleted")
        }
    }

    // --- NOTEBOOK ACTIONS ---

    fun saveNote(
        noteId: String?,
        title: String,
        content: String,
        category: NoteCategory,
        dateEpochDay: Long,
        pinned: Boolean,
        reminderCompleted: Boolean
    ) {
        viewModelScope.launch {
            val res = repository.saveNote(noteId, title, content, category, dateEpochDay, pinned, reminderCompleted)
            emitResultFeedback(res, if (noteId == null) "Note saved" else "Note updated")
        }
    }

    fun toggleNoteReminder(note: NoteEntry) {
        viewModelScope.launch {
            val res = repository.toggleNoteReminder(note.id, !note.reminderCompleted)
            emitResultFeedback(res)
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            val res = repository.deleteNote(noteId)
            emitResultFeedback(res, "Note deleted")
        }
    }

    // --- NOTEBOOK PRO ACTIONS ---

    fun createProSheet(title: String, metricLabel: String, sortOrder: Long) {
        viewModelScope.launch {
            val res = repository.createProSheet(title, metricLabel, sortOrder)
            res.onSuccess { newId ->
                _selectedProSheetId.value = newId
                _feedbackMessages.tryEmit("Sheet \"$title\" created")
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.localizedMessage ?: "Failed to create sheet")
            }
        }
    }

    fun updateProSheet(sheetId: String, title: String, metricLabel: String) {
        viewModelScope.launch {
            val res = repository.updateProSheet(sheetId, title, metricLabel)
            emitResultFeedback(res, "Sheet updated")
        }
    }

    fun deleteProSheet(sheetId: String) {
        viewModelScope.launch {
            if (_selectedProSheetId.value == sheetId) {
                _selectedProSheetId.value = null
            }
            val res = repository.deleteProSheet(sheetId)
            emitResultFeedback(res, "Sheet deleted")
        }
    }

    fun saveProRow(
        sheetId: String,
        rowId: String?,
        rowIndex: Long,
        rowLabel: String,
        noteText: String,
        photoData: String,
        stars: Long,
        numericValue: Double,
        valueNote: String
    ) {
        viewModelScope.launch {
            val res = repository.saveProRow(
                sheetId = sheetId,
                rowId = rowId,
                rowIndex = rowIndex,
                rowLabel = rowLabel,
                noteText = noteText,
                photoData = photoData,
                stars = stars,
                numericValue = numericValue,
                valueNote = valueNote
            )
            emitResultFeedback(res, if (rowId == null) "Row added" else "Row updated")
        }
    }

    fun updateProRowOppositeScore(
        sheetId: String,
        rowId: String,
        stars: Long? = null,
        numericValue: Double? = null,
        valueNote: String? = null
    ) {
        viewModelScope.launch {
            val res = repository.updateProRowOppositeScore(sheetId, rowId, stars, numericValue, valueNote)
            emitResultFeedback(res)
        }
    }

    fun deleteProRow(sheetId: String, rowId: String) {
        viewModelScope.launch {
            val res = repository.deleteProRow(sheetId, rowId)
            emitResultFeedback(res, "Row removed")
        }
    }

    // --- ALARM ACTIONS ---

    fun saveAlarm(
        alarmId: String?,
        label: String,
        hour: Long,
        minute: Long,
        enabled: Boolean,
        vibrate: Boolean,
        requestCode: Long
    ) {
        viewModelScope.launch {
            val res = repository.saveAlarm(alarmId, label, hour, minute, enabled, vibrate, requestCode)
            emitResultFeedback(res, if (alarmId == null) "Alarm set" else "Alarm updated")
        }
    }

    fun toggleAlarm(alarm: AlarmEntry) {
        viewModelScope.launch {
            val res = repository.toggleAlarm(alarm.id, !alarm.enabled)
            emitResultFeedback(res)
        }
    }

    fun deleteAlarm(alarmId: String) {
        viewModelScope.launch {
            val res = repository.deleteAlarm(alarmId)
            emitResultFeedback(res, "Alarm deleted")
        }
    }

    // --- CLOCK: STOPWATCH, COUNTDOWN, WORKOUT REST TIMER ---

    fun toggleStopwatch() {
        val currentlyRunning = _clockState.value.stopwatchRunning
        if (currentlyRunning) {
            stopwatchJob?.cancel()
            _clockState.value = _clockState.value.copy(stopwatchRunning = false)
        } else {
            _clockState.value = _clockState.value.copy(stopwatchRunning = true)
            stopwatchJob = viewModelScope.launch {
                var lastTick = System.currentTimeMillis()
                while (true) {
                    delay(50L)
                    val now = System.currentTimeMillis()
                    val delta = now - lastTick
                    lastTick = now
                    _clockState.value = _clockState.value.copy(
                        stopwatchElapsedMs = _clockState.value.stopwatchElapsedMs + delta
                    )
                }
            }
        }
    }

    fun lapStopwatch() {
        val elapsed = _clockState.value.stopwatchElapsedMs
        if (elapsed > 0L) {
            _clockState.value = _clockState.value.copy(
                stopwatchLapsMs = listOf(elapsed) + _clockState.value.stopwatchLapsMs
            )
        }
    }

    fun resetStopwatch() {
        stopwatchJob?.cancel()
        _clockState.value = _clockState.value.copy(
            stopwatchRunning = false,
            stopwatchElapsedMs = 0L,
            stopwatchLapsMs = emptyList()
        )
    }

    fun setCountdownDurationSeconds(seconds: Long) {
        countdownJob?.cancel()
        val ms = (seconds * 1000L).coerceIn(5_000L, 3600_000L)
        _clockState.value = _clockState.value.copy(
            countdownTotalMs = ms,
            countdownRemainingMs = ms,
            countdownRunning = false
        )
    }

    fun toggleCountdown() {
        val state = _clockState.value
        if (state.countdownRunning) {
            countdownJob?.cancel()
            _clockState.value = state.copy(countdownRunning = false)
        } else {
            val startMs = if (state.countdownRemainingMs <= 0L) state.countdownTotalMs else state.countdownRemainingMs
            _clockState.value = state.copy(countdownRunning = true, countdownRemainingMs = startMs)
            countdownJob = viewModelScope.launch {
                var remaining = startMs
                while (remaining > 0L) {
                    delay(200L)
                    remaining = (remaining - 200L).coerceAtLeast(0L)
                    _clockState.value = _clockState.value.copy(countdownRemainingMs = remaining)
                }
                _clockState.value = _clockState.value.copy(countdownRunning = false)
                _timerEvents.tryEmit(TimerEvent.CountdownFinished("Countdown Timer Complete"))
            }
        }
    }

    fun resetCountdown() {
        countdownJob?.cancel()
        _clockState.value = _clockState.value.copy(
            countdownRunning = false,
            countdownRemainingMs = _clockState.value.countdownTotalMs
        )
    }

    fun startRestTimer(seconds: Int, label: String = "Workout Rest") {
        val safeSec = seconds.coerceIn(5, 1800)
        restJob?.cancel()
        _clockState.value = _clockState.value.copy(
            restLabel = label,
            restTotalSeconds = safeSec,
            restRemainingSeconds = safeSec,
            restRunning = true
        )
        restJob = viewModelScope.launch {
            var remaining = safeSec
            while (remaining > 0) {
                delay(1000L)
                remaining -= 1
                _clockState.value = _clockState.value.copy(restRemainingSeconds = remaining)
            }
            _clockState.value = _clockState.value.copy(restRunning = false)
            _timerEvents.tryEmit(TimerEvent.RestTimerFinished(label))
        }
    }

    fun stopRestTimer() {
        restJob?.cancel()
        _clockState.value = _clockState.value.copy(restRunning = false, restRemainingSeconds = 0)
    }

    private companion object {
        const val TAG = "AquaOsVM"
    }
}
