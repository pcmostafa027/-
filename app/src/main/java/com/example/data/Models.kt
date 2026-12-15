package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class WorkoutSession(
    @DocumentId val id: String = "",
    val title: String = "",
    val focusArea: String = "",
    val dateEpochDay: Long = 0L,
    val durationMinutes: Long = 45L,
    val notes: String = "",
    val completed: Boolean = false,
    val exerciseCount: Long = 0L,
    val totalVolumeKg: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkoutExercise(
    @DocumentId val id: String = "",
    val name: String = "",
    val sets: Long = 3L,
    val reps: Long = 10L,
    val weightKg: Double = 0.0,
    val restSeconds: Long = 60L,
    val videoUrl: String = "",
    val notes: String = "",
    val completedSets: Long = 0L,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class MealSlot(val label: String) {
    BREAKFAST("Breakfast"),
    LUNCH("Lunch"),
    DINNER("Dinner"),
    SNACK("Snack");

    companion object {
        fun fromRaw(raw: String): MealSlot =
            entries.firstOrNull { it.name == raw } ?: BREAKFAST
    }
}

@Keep
@IgnoreExtraProperties
data class MealEntry(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val slot: String = MealSlot.BREAKFAST.name,
    val dateEpochDay: Long = 0L,
    val calories: Long = 0L,
    val proteinGrams: Double = 0.0,
    val carbsGrams: Double = 0.0,
    val fatGrams: Double = 0.0,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun slotEnum(): MealSlot = MealSlot.fromRaw(slot)
}

enum class NoteCategory(val label: String) {
    DAILY("Daily"),
    WORKOUT("Workout"),
    REMINDER("Reminder");

    companion object {
        fun fromRaw(raw: String): NoteCategory =
            entries.firstOrNull { it.name == raw } ?: DAILY
    }
}

@Keep
@IgnoreExtraProperties
data class NoteEntry(
    @DocumentId val id: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = NoteCategory.DAILY.name,
    val dateEpochDay: Long = 0L,
    val pinned: Boolean = false,
    val reminderCompleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): NoteCategory = NoteCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class AlarmEntry(
    @DocumentId val id: String = "",
    val label: String = "",
    val hour: Long = 7L,
    val minute: Long = 0L,
    val enabled: Boolean = true,
    val vibrate: Boolean = true,
    val requestCode: Long = 1000L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProSheet(
    @DocumentId val id: String = "",
    val title: String = "",
    val metricLabel: String = "Value",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProSheetRow(
    @DocumentId val id: String = "",
    val rowIndex: Long = 0L,
    val rowLabel: String = "",
    val noteText: String = "",
    val photoData: String = "",
    val stars: Long = 0L,
    val numericValue: Double = 0.0,
    val valueNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

