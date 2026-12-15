package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AquaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.guardFirestoreStream(uid: String, path: String): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw error
    }

    // --- WORKOUT SESSIONS ---

    fun observeWorkouts(userId: String): Flow<List<WorkoutSession>> = flow {
        val path = "users/$userId/workouts"
        emitAll(
            db.collection("users").document(userId).collection("workouts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WorkoutSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<WorkoutSession> { it.dateEpochDay }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .guardFirestoreStream(userId, path)
        )
    }

    suspend fun createWorkout(
        title: String,
        focusArea: String,
        dateEpochDay: Long,
        durationMinutes: Long,
        notes: String
    ): Result<String> {
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Workout title is required."))
        var docPath = "users/unauthenticated/workouts"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("workouts").document()
            docPath = docRef.path
            val payload = mapOf(
                "title" to cleanTitle,
                "focusArea" to focusArea.trim().take(40),
                "dateEpochDay" to dateEpochDay.coerceIn(0L, 100000L),
                "durationMinutes" to durationMinutes.coerceIn(0L, 600L),
                "notes" to notes.trim().take(1000),
                "completed" to false,
                "exerciseCount" to 0L,
                "totalVolumeKg" to 0.0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateWorkoutCompletion(
        workoutId: String,
        completed: Boolean,
        durationMinutes: Long? = null,
        notes: String? = null
    ): Result<Unit> {
        if (workoutId.isBlank()) return Result.failure(IllegalArgumentException("Workout ID required."))
        var docPath = "users/unauthenticated/workouts/$workoutId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("workouts").document(workoutId)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any>(
                "completed" to completed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (durationMinutes != null) updates["durationMinutes"] = durationMinutes.coerceIn(0L, 600L)
            if (notes != null) updates["notes"] = notes.trim().take(1000)
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkout(workoutId: String): Result<Unit> {
        if (workoutId.isBlank()) return Result.failure(IllegalArgumentException("Workout ID required."))
        var docPath = "users/unauthenticated/workouts/$workoutId"
        return try {
            val uid = requireUserId()
            val workoutRef = db.collection("users").document(uid).collection("workouts").document(workoutId)
            docPath = workoutRef.path
            val exercises = workoutRef.collection("exercises").get().await()
            val batch = db.batch()
            exercises.documents.forEach { batch.delete(it.reference) }
            batch.delete(workoutRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- WORKOUT EXERCISES ---

    fun observeExercises(userId: String, workoutId: String): Flow<List<WorkoutExercise>> = flow {
        val path = "users/$userId/workouts/$workoutId/exercises"
        emitAll(
            db.collection("users").document(userId)
                .collection("workouts").document(workoutId)
                .collection("exercises")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WorkoutExercise::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.sortOrder }
                }
                .guardFirestoreStream(userId, path)
        )
    }

    private suspend fun recalculateWorkoutSummary(uid: String, workoutId: String) {
        val workoutRef = db.collection("users").document(uid).collection("workouts").document(workoutId)
        val snap = workoutRef.collection("exercises").get().await()
        val list = snap.toObjects(WorkoutExercise::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val count = list.size.toLong().coerceIn(0L, 200L)
        val volume = list.sumOf { ex -> ex.sets * ex.reps * ex.weightKg }.coerceIn(0.0, 1_000_000.0)
        workoutRef.update(
            mapOf(
                "exerciseCount" to count,
                "totalVolumeKg" to volume,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun saveExercise(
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
    ): Result<Unit> {
        val cleanName = name.trim().take(80)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Exercise name is required."))
        var docPath = "users/unauthenticated/workouts/$workoutId/exercises"
        return try {
            val uid = requireUserId()
            val exColl = db.collection("users").document(uid)
                .collection("workouts").document(workoutId)
                .collection("exercises")
            val safeSets = sets.coerceIn(1L, 50L)
            val safeReps = reps.coerceIn(1L, 500L)
            val safeWeight = weightKg.coerceIn(0.0, 2000.0)
            val safeRest = restSeconds.coerceIn(0L, 1800L)
            val safeCompleted = completedSets.coerceIn(0L, safeSets)
            val safeOrder = sortOrder.coerceIn(0L, 500L)

            if (exerciseId.isNullOrBlank()) {
                val docRef = exColl.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "name" to cleanName,
                        "sets" to safeSets,
                        "reps" to safeReps,
                        "weightKg" to safeWeight,
                        "restSeconds" to safeRest,
                        "videoUrl" to videoUrl.trim().take(500),
                        "notes" to notes.trim().take(1000),
                        "completedSets" to safeCompleted,
                        "sortOrder" to safeOrder,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = exColl.document(exerciseId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "sets" to safeSets,
                        "reps" to safeReps,
                        "weightKg" to safeWeight,
                        "restSeconds" to safeRest,
                        "videoUrl" to videoUrl.trim().take(500),
                        "notes" to notes.trim().take(1000),
                        "completedSets" to safeCompleted,
                        "sortOrder" to safeOrder,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            recalculateWorkoutSummary(uid, workoutId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementCompletedSets(workoutId: String, exercise: WorkoutExercise): Result<Unit> {
        val next = if (exercise.completedSets >= exercise.sets) 0L else exercise.completedSets + 1L
        return saveExercise(
            workoutId = workoutId,
            exerciseId = exercise.id,
            name = exercise.name,
            sets = exercise.sets,
            reps = exercise.reps,
            weightKg = exercise.weightKg,
            restSeconds = exercise.restSeconds,
            videoUrl = exercise.videoUrl,
            notes = exercise.notes,
            completedSets = next,
            sortOrder = exercise.sortOrder
        )
    }

    suspend fun deleteExercise(workoutId: String, exerciseId: String): Result<Unit> {
        var docPath = "users/unauthenticated/workouts/$workoutId/exercises/$exerciseId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("workouts").document(workoutId)
                .collection("exercises").document(exerciseId)
            docPath = docRef.path
            docRef.delete().await()
            recalculateWorkoutSummary(uid, workoutId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- MEALS ---

    fun observeMeals(userId: String): Flow<List<MealEntry>> = flow {
        val path = "users/$userId/meals"
        emitAll(
            db.collection("users").document(userId).collection("meals")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MealEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<MealEntry> { it.dateEpochDay }
                            .thenBy { it.slotEnum().ordinal }
                            .thenBy { it.createdAt?.seconds ?: 0L }
                    )
                }
                .guardFirestoreStream(userId, path)
        )
    }

    suspend fun saveMeal(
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
    ): Result<Unit> {
        val cleanName = name.trim().take(80)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Meal name is required."))
        var docPath = "users/unauthenticated/meals"
        return try {
            val uid = requireUserId()
            val coll = db.collection("users").document(uid).collection("meals")
            val safeCal = calories.coerceIn(0L, 10000L)
            val safeP = proteinGrams.coerceIn(0.0, 1000.0)
            val safeC = carbsGrams.coerceIn(0.0, 1000.0)
            val safeF = fatGrams.coerceIn(0.0, 1000.0)
            val safeDay = dateEpochDay.coerceIn(0L, 100000L)

            if (mealId.isNullOrBlank()) {
                val docRef = coll.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "name" to cleanName,
                        "description" to description.trim().take(500),
                        "slot" to slot.name,
                        "dateEpochDay" to safeDay,
                        "calories" to safeCal,
                        "proteinGrams" to safeP,
                        "carbsGrams" to safeC,
                        "fatGrams" to safeF,
                        "completed" to completed,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = coll.document(mealId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "description" to description.trim().take(500),
                        "slot" to slot.name,
                        "dateEpochDay" to safeDay,
                        "calories" to safeCal,
                        "proteinGrams" to safeP,
                        "carbsGrams" to safeC,
                        "fatGrams" to safeF,
                        "completed" to completed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleMealCompleted(mealId: String, completed: Boolean): Result<Unit> {
        var docPath = "users/unauthenticated/meals/$mealId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("meals").document(mealId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMeal(mealId: String): Result<Unit> {
        var docPath = "users/unauthenticated/meals/$mealId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("meals").document(mealId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- PERSONAL NOTEBOOK ---

    fun observeNotes(userId: String): Flow<List<NoteEntry>> = flow {
        val path = "users/$userId/notes"
        emitAll(
            db.collection("users").document(userId).collection("notes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        NoteEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<NoteEntry> { it.pinned }
                            .thenByDescending { it.dateEpochDay }
                            .thenByDescending { it.updatedAt?.seconds ?: 0L }
                    )
                }
                .guardFirestoreStream(userId, path)
        )
    }

    suspend fun saveNote(
        noteId: String?,
        title: String,
        content: String,
        category: NoteCategory,
        dateEpochDay: Long,
        pinned: Boolean,
        reminderCompleted: Boolean
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Note title is required."))
        var docPath = "users/unauthenticated/notes"
        return try {
            val uid = requireUserId()
            val coll = db.collection("users").document(uid).collection("notes")
            val safeDay = dateEpochDay.coerceIn(0L, 100000L)
            if (noteId.isNullOrBlank()) {
                val docRef = coll.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "title" to cleanTitle,
                        "content" to content.trim().take(5000),
                        "category" to category.name,
                        "dateEpochDay" to safeDay,
                        "pinned" to pinned,
                        "reminderCompleted" to reminderCompleted,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = coll.document(noteId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "content" to content.trim().take(5000),
                        "category" to category.name,
                        "dateEpochDay" to safeDay,
                        "pinned" to pinned,
                        "reminderCompleted" to reminderCompleted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleNoteReminder(noteId: String, completed: Boolean): Result<Unit> {
        var docPath = "users/unauthenticated/notes/$noteId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("notes").document(noteId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "reminderCompleted" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> {
        var docPath = "users/unauthenticated/notes/$noteId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("notes").document(noteId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- ALARMS ---

    fun observeAlarms(userId: String): Flow<List<AlarmEntry>> = flow {
        val path = "users/$userId/alarms"
        emitAll(
            db.collection("users").document(userId).collection("alarms")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AlarmEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<AlarmEntry> { it.hour }.thenBy { it.minute })
                }
                .guardFirestoreStream(userId, path)
        )
    }

    suspend fun saveAlarm(
        alarmId: String?,
        label: String,
        hour: Long,
        minute: Long,
        enabled: Boolean,
        vibrate: Boolean,
        requestCode: Long
    ): Result<Unit> {
        var docPath = "users/unauthenticated/alarms"
        return try {
            val uid = requireUserId()
            val coll = db.collection("users").document(uid).collection("alarms")
            val safeHour = hour.coerceIn(0L, 23L)
            val safeMin = minute.coerceIn(0L, 59L)
            val safeReq = requestCode.coerceIn(0L, Int.MAX_VALUE.toLong())
            if (alarmId.isNullOrBlank()) {
                val docRef = coll.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "label" to label.trim().take(80),
                        "hour" to safeHour,
                        "minute" to safeMin,
                        "enabled" to enabled,
                        "vibrate" to vibrate,
                        "requestCode" to safeReq,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = coll.document(alarmId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "label" to label.trim().take(80),
                        "hour" to safeHour,
                        "minute" to safeMin,
                        "enabled" to enabled,
                        "vibrate" to vibrate,
                        "requestCode" to safeReq,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleAlarm(alarmId: String, enabled: Boolean): Result<Unit> {
        var docPath = "users/unauthenticated/alarms/$alarmId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("alarms").document(alarmId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAlarm(alarmId: String): Result<Unit> {
        var docPath = "users/unauthenticated/alarms/$alarmId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("alarms").document(alarmId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- NOTEBOOK PRO (EXCEL WORKBOOK SHEETS & ROWS) ---

    fun observeProSheets(userId: String): Flow<List<ProSheet>> = flow {
        val path = "users/$userId/proSheets"
        emitAll(
            db.collection("users").document(userId).collection("proSheets")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ProSheet::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<ProSheet> { it.sortOrder }
                            .thenBy { it.createdAt?.seconds ?: 0L }
                    )
                }
                .guardFirestoreStream(userId, path)
        )
    }

    suspend fun createProSheet(
        title: String,
        metricLabel: String,
        sortOrder: Long,
        seedStarterRow: Boolean = true
    ): Result<String> {
        val cleanTitle = title.trim().take(60)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Sheet title is required."))
        var docPath = "users/unauthenticated/proSheets"
        return try {
            val uid = requireUserId()
            val sheetsColl = db.collection("users").document(uid).collection("proSheets")
            val sheetRef = sheetsColl.document()
            docPath = sheetRef.path
            val safeOrder = sortOrder.coerceIn(0L, 200L)
            val cleanMetric = metricLabel.trim().take(40).ifEmpty { "Value" }

            val batch = db.batch()
            batch.set(
                sheetRef,
                mapOf(
                    "title" to cleanTitle,
                    "metricLabel" to cleanMetric,
                    "sortOrder" to safeOrder,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (seedStarterRow) {
                val starterRowRef = sheetRef.collection("rows").document()
                batch.set(
                    starterRowRef,
                    mapOf(
                        "rowIndex" to 0L,
                        "rowLabel" to "Row 1",
                        "noteText" to "",
                        "photoData" to "",
                        "stars" to 0L,
                        "numericValue" to 0.0,
                        "valueNote" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(sheetRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProSheet(sheetId: String, title: String, metricLabel: String): Result<Unit> {
        val cleanTitle = title.trim().take(60)
        if (sheetId.isBlank() || cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Sheet title is required."))
        }
        var docPath = "users/unauthenticated/proSheets/$sheetId"
        return try {
            val uid = requireUserId()
            val sheetRef = db.collection("users").document(uid).collection("proSheets").document(sheetId)
            docPath = sheetRef.path
            sheetRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "metricLabel" to metricLabel.trim().take(40).ifEmpty { "Value" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProSheet(sheetId: String): Result<Unit> {
        if (sheetId.isBlank()) return Result.failure(IllegalArgumentException("Sheet ID required."))
        var docPath = "users/unauthenticated/proSheets/$sheetId"
        return try {
            val uid = requireUserId()
            val sheetRef = db.collection("users").document(uid).collection("proSheets").document(sheetId)
            docPath = sheetRef.path
            val rowsSnap = sheetRef.collection("rows").get().await()
            val batch = db.batch()
            rowsSnap.documents.forEach { batch.delete(it.reference) }
            batch.delete(sheetRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeProRows(userId: String, sheetId: String): Flow<List<ProSheetRow>> = flow {
        val path = "users/$userId/proSheets/$sheetId/rows"
        emitAll(
            db.collection("users").document(userId)
                .collection("proSheets").document(sheetId)
                .collection("rows")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ProSheetRow::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<ProSheetRow> { it.rowIndex }
                            .thenBy { it.createdAt?.seconds ?: 0L }
                    )
                }
                .guardFirestoreStream(userId, path)
        )
    }

    suspend fun saveProRow(
        sheetId: String,
        rowId: String?,
        rowIndex: Long,
        rowLabel: String,
        noteText: String,
        photoData: String,
        stars: Long,
        numericValue: Double,
        valueNote: String
    ): Result<String> {
        if (sheetId.isBlank()) return Result.failure(IllegalArgumentException("Sheet ID is required."))
        var docPath = "users/unauthenticated/proSheets/$sheetId/rows"
        return try {
            val uid = requireUserId()
            val rowsColl = db.collection("users").document(uid)
                .collection("proSheets").document(sheetId)
                .collection("rows")

            val safeIndex = rowIndex.coerceIn(0L, 500L)
            val cleanLabel = rowLabel.trim().take(60)
            val cleanNote = noteText.trim().take(2000)
            val cleanPhoto = photoData.take(180_000)
            val safeStars = stars.coerceIn(0L, 5L)
            val safeValue = if (numericValue.isFinite()) {
                numericValue.coerceIn(-1_000_000_000.0, 1_000_000_000.0)
            } else {
                0.0
            }
            val cleanValueNote = valueNote.trim().take(40)

            if (rowId.isNullOrBlank()) {
                val docRef = rowsColl.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "rowIndex" to safeIndex,
                        "rowLabel" to cleanLabel,
                        "noteText" to cleanNote,
                        "photoData" to cleanPhoto,
                        "stars" to safeStars,
                        "numericValue" to safeValue,
                        "valueNote" to cleanValueNote,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docRef.id)
            } else {
                val docRef = rowsColl.document(rowId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "rowIndex" to safeIndex,
                        "rowLabel" to cleanLabel,
                        "noteText" to cleanNote,
                        "photoData" to cleanPhoto,
                        "stars" to safeStars,
                        "numericValue" to safeValue,
                        "valueNote" to cleanValueNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(rowId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProRowOppositeScore(
        sheetId: String,
        rowId: String,
        stars: Long? = null,
        numericValue: Double? = null,
        valueNote: String? = null
    ): Result<Unit> {
        if (sheetId.isBlank() || rowId.isBlank()) {
            return Result.failure(IllegalArgumentException("Sheet and row ID are required."))
        }
        var docPath = "users/unauthenticated/proSheets/$sheetId/rows/$rowId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("proSheets").document(sheetId)
                .collection("rows").document(rowId)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (stars != null) updates["stars"] = stars.coerceIn(0L, 5L)
            if (numericValue != null) {
                updates["numericValue"] = if (numericValue.isFinite()) {
                    numericValue.coerceIn(-1_000_000_000.0, 1_000_000_000.0)
                } else {
                    0.0
                }
            }
            if (valueNote != null) updates["valueNote"] = valueNote.trim().take(40)
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProRow(sheetId: String, rowId: String): Result<Unit> {
        if (sheetId.isBlank() || rowId.isBlank()) {
            return Result.failure(IllegalArgumentException("Sheet and row ID are required."))
        }
        var docPath = "users/unauthenticated/proSheets/$sheetId/rows/$rowId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("proSheets").document(sheetId)
                .collection("rows").document(rowId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
