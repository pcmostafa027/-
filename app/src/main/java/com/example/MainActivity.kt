package com.example

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.clock.AquaNotifier
import com.example.core.AquaSoundEngine
import com.example.core.configureAppCheck
import com.example.core.signOut
import com.example.data.AquaRepository
import com.example.data.SettingsRepository
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.data.UserSettings
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ClockScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GeminiAssistantScreen
import com.example.ui.screens.MealPlannerScreen
import com.example.ui.screens.NotebookProScreen
import com.example.ui.screens.NotebookScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ThemeScreen
import com.example.ui.screens.WorkoutJournalScreen
import com.example.ui.theme.AquaOSTheme
import com.example.ui.theme.LocalGlassColorIntensity
import com.example.ui.theme.LocalIconGlassColors
import com.example.ui.theme.resolveGlassColor
import com.example.ui.underwater.AquaDiveViewport
import com.example.ui.underwater.DiveDirection
import com.example.ui.underwater.DiveOriginTracker
import com.example.ui.underwater.DiveTransitionRequest
import com.example.ui.underwater.FloorEntry
import com.example.ui.underwater.LocalAmbientCausticsEnabled
import com.example.ui.underwater.LocalAquaSoundEngine
import com.example.ui.underwater.LocalDiveOriginTracker
import com.example.ui.underwater.LocalFloorDepth
import com.example.ui.underwater.LocalGyroTiltState
import com.example.ui.underwater.LocalIsDarkTheme
import com.example.ui.underwater.LocalUnderwaterIntensity
import com.example.ui.underwater.MAX_BUILDING_FLOORS
import com.example.ui.underwater.SubmergedFloorHud
import com.example.ui.underwater.UnderwaterBackdrop
import com.example.ui.underwater.liquidGlassSheen
import com.example.ui.underwater.oceanWaveSheet
import com.example.ui.underwater.rememberGyroTiltState
import com.example.ui.underwater.underwaterInteractive
import com.example.viewmodel.AquaOsViewModel
import com.example.viewmodel.GeminiAssistantViewModel
import com.example.viewmodel.SettingsViewModel
import com.example.viewmodel.TimerEvent
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import java.time.LocalDate

object AquaRoutes {
    const val DASHBOARD = "dashboard"
    const val WORKOUT = "workout"
    const val MEALS = "meals"
    const val CLOCK = "clock"
    const val NOTEBOOK = "notebook"
    const val NOTEBOOK_PRO = "notebook_pro"
    const val GEMINI = "gemini"
    const val THEME = "theme"
    const val SETTINGS = "settings"
}

private data class DockDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

private val DockDestinations = listOf(
    DockDestination(AquaRoutes.DASHBOARD, "OS", Icons.Rounded.GridView, "nav_dashboard"),
    DockDestination(AquaRoutes.WORKOUT, "Train", Icons.Rounded.FitnessCenter, "nav_workout"),
    DockDestination(AquaRoutes.MEALS, "Meals", Icons.Rounded.Restaurant, "nav_meals"),
    DockDestination(AquaRoutes.CLOCK, "Clock", Icons.Rounded.AccessTime, "nav_clock"),
    DockDestination(AquaRoutes.NOTEBOOK, "Notes", Icons.Rounded.EditNote, "nav_notebook"),
    DockDestination(AquaRoutes.NOTEBOOK_PRO, "Pro", Icons.Rounded.TableChart, "nav_notebook_pro"),
    DockDestination(AquaRoutes.GEMINI, "AI", Icons.Rounded.AutoAwesome, "nav_gemini")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Step 1: Configure Firebase App Check with launch intent before any UI or Firebase calls.
        configureAppCheck(this, intent)
        AquaNotifier.ensureChannel(this)
        enableEdgeToEdge()
        enableHighRefreshRate()

        setContent {
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        SettingsViewModel(SettingsRepository(app))
                    }
                }
            )
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            val appContext = applicationContext
            val soundEngine = remember(appContext) { AquaSoundEngine(appContext) }
            val lifecycleOwner = LocalLifecycleOwner.current

            LaunchedEffect(
                settings.ambientMusicEnabled,
                settings.customAmbientPath,
                settings.ambientMusicVolume,
                settings.buttonSoundEnabled,
                settings.customClickPath,
                settings.buttonSoundVolume,
                settings.clickSoundStyle
            ) {
                soundEngine.applyAudioSettings(
                    ambientMusicEnabled = settings.ambientMusicEnabled,
                    customAmbientPath = settings.customAmbientPath,
                    ambientMusicVolume = settings.ambientMusicVolume,
                    buttonSoundEnabled = settings.buttonSoundEnabled,
                    customClickPath = settings.customClickPath,
                    buttonSoundVolume = settings.buttonSoundVolume,
                    clickSoundStyle = settings.clickSoundStyle
                )
            }

            DisposableEffect(lifecycleOwner, soundEngine) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> soundEngine.setForeground(true)
                        Lifecycle.Event.ON_PAUSE -> soundEngine.setForeground(false)
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            DisposableEffect(soundEngine) {
                onDispose {
                    soundEngine.release()
                }
            }

            var currentFloorDepth by remember { mutableIntStateOf(1) }
            val diveOriginTracker = remember { DiveOriginTracker() }
            val gyroTiltState = rememberGyroTiltState(enabled = settings.gyroscopeEnabled)

            AquaOSTheme(
                darkTheme = isDark,
                dynamicColor = settings.useDynamicColor
            ) {
                CompositionLocalProvider(
                    LocalUnderwaterIntensity provides settings.underwaterIntensity,
                    LocalAmbientCausticsEnabled provides settings.ambientCausticsEnabled,
                    LocalIsDarkTheme provides isDark,
                    LocalFloorDepth provides currentFloorDepth,
                    LocalAquaSoundEngine provides soundEngine,
                    LocalDiveOriginTracker provides diveOriginTracker,
                    LocalGyroTiltState provides gyroTiltState,
                    LocalIconGlassColors provides settings.iconGlassColors,
                    LocalGlassColorIntensity provides settings.glassColorIntensity
                ) {
                    UnderwaterBackdrop {
                        AquaOsAppContent(
                            settings = settings,
                            settingsViewModel = settingsViewModel,
                            onFloorDepthChanged = { currentFloorDepth = it }
                        )
                    }
                }
            }
        }
    }

    private fun enableHighRefreshRate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val currentDisplay = display ?: return
            val currentMode = currentDisplay.mode
            val highestRefreshMode = currentDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
            if (highestRefreshMode != null && highestRefreshMode.modeId != currentMode.modeId) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = highestRefreshMode.modeId
                }
            }
        }
    }
}

@Composable
private fun AquaOsAppContent(
    settings: UserSettings,
    settingsViewModel: SettingsViewModel,
    onFloorDepthChanged: (Int) -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    LaunchedEffect(user == null) {
        if (user == null) onFloorDepthChanged(1)
    }

    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedAquaOsShell(
                currentUserId = user.uid,
                userName = user.displayName,
                userEmail = user.email,
                settings = settings,
                settingsViewModel = settingsViewModel,
                onFloorDepthChanged = onFloorDepthChanged
            )
        }
    }
}

@Composable
private fun AuthenticatedAquaOsShell(
    currentUserId: String,
    userName: String?,
    userEmail: String?,
    settings: UserSettings,
    settingsViewModel: SettingsViewModel,
    onFloorDepthChanged: (Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val aquaViewModel: AquaOsViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AquaOsViewModel(AquaRepository(db), currentUserId)
            }
        }
    )

    val geminiViewModel: GeminiAssistantViewModel = viewModel(key = "gemini_$currentUserId")

    val workoutsState by aquaViewModel.workoutsState.collectAsStateWithLifecycle()
    val selectedWorkoutId by aquaViewModel.selectedWorkoutId.collectAsStateWithLifecycle()
    val exercisesState by aquaViewModel.selectedWorkoutExercisesState.collectAsStateWithLifecycle()
    val mealsState by aquaViewModel.mealsState.collectAsStateWithLifecycle()
    val notesState by aquaViewModel.notesState.collectAsStateWithLifecycle()
    val alarmsState by aquaViewModel.alarmsState.collectAsStateWithLifecycle()
    val proSheetsState by aquaViewModel.proSheetsState.collectAsStateWithLifecycle()
    val selectedProSheetId by aquaViewModel.selectedProSheetId.collectAsStateWithLifecycle()
    val proRowsState by aquaViewModel.selectedProRowsState.collectAsStateWithLifecycle()
    val clockState by aquaViewModel.clockState.collectAsStateWithLifecycle()
    val geminiMessages by geminiViewModel.messages.collectAsStateWithLifecycle()
    val geminiUiState by geminiViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(aquaViewModel) {
        aquaViewModel.feedbackMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(aquaViewModel, settings.timerNotificationsEnabled, settings.timerVibrationEnabled) {
        aquaViewModel.timerEvents.collect { event ->
            val (id, title, body) = when (event) {
                is TimerEvent.CountdownFinished -> Triple(3001, event.label, "Your My Fitness Life countdown timer has finished.")
                is TimerEvent.RestTimerFinished -> Triple(3002, event.label, "Rest complete. Ready for your next set!")
            }
            if (settings.timerNotificationsEnabled) {
                AquaNotifier.postTimerOrAlarmNotification(
                    context = context,
                    notificationId = id,
                    title = title,
                    body = body,
                    vibrate = settings.timerVibrationEnabled
                )
            } else if (settings.timerVibrationEnabled) {
                AquaNotifier.triggerHapticPulse(context)
            }
            snackbarHostState.showSnackbar("$title finished")
        }
    }

    var floorStack by remember {
        mutableStateOf(listOf(FloorEntry(AquaRoutes.DASHBOARD, "Main Lobby")))
    }
    var activeTransition by remember { mutableStateOf<DiveTransitionRequest?>(null) }

    val displayedEntry = floorStack.last()
    val currentRoute = displayedEntry.route
    val currentFloor = floorStack.size

    LaunchedEffect(currentFloor) {
        onFloorDepthChanged(currentFloor)
    }

    fun routeLabel(route: String, workoutId: String?): String = when (route) {
        AquaRoutes.DASHBOARD -> "Main Lobby"
        AquaRoutes.WORKOUT -> if (workoutId != null) "Session Detail" else "Workout Journal"
        AquaRoutes.MEALS -> "Meal Planner"
        AquaRoutes.CLOCK -> "Clock & Timer"
        AquaRoutes.NOTEBOOK -> "Notebook"
        AquaRoutes.NOTEBOOK_PRO -> "Notebook Pro"
        AquaRoutes.GEMINI -> "Gemini AI"
        AquaRoutes.THEME -> "Theme Studio"
        AquaRoutes.SETTINGS -> "Settings"
        else -> "Floor"
    }

    fun diveBack() {
        if (activeTransition != null || floorStack.size <= 1) return
        val prevStack = floorStack.dropLast(1)
        val targetEntry = prevStack.last()
        activeTransition = DiveTransitionRequest(
            id = System.nanoTime(),
            direction = DiveDirection.SURFACE_UP,
            targetFloor = prevStack.size,
            targetLabel = targetEntry.label,
            onCommitAtBlackout = {
                floorStack = prevStack
                aquaViewModel.selectWorkout(
                    if (targetEntry.route == AquaRoutes.WORKOUT) targetEntry.workoutId else null
                )
            }
        )
    }

    fun surfaceToLobby() {
        if (activeTransition != null || floorStack.size <= 1) return
        val lobby = floorStack.first()
        activeTransition = DiveTransitionRequest(
            id = System.nanoTime(),
            direction = DiveDirection.SURFACE_UP,
            targetFloor = 1,
            targetLabel = lobby.label,
            onCommitAtBlackout = {
                floorStack = listOf(lobby)
                aquaViewModel.selectWorkout(null)
            }
        )
    }

    fun diveTo(route: String, workoutId: String? = null) {
        if (activeTransition != null) return
        val current = floorStack.last()
        if (current.route == route && current.workoutId == workoutId) return

        // Tapping Main OS / Lobby surfaces all the way back to Floor 1
        if (route == AquaRoutes.DASHBOARD && floorStack.size > 1) {
            surfaceToLobby()
            return
        }

        // Tapping Workout tab while inside a Session Detail surfaces 1 floor up to the list
        if (route == AquaRoutes.WORKOUT &&
            workoutId == null &&
            current.route == AquaRoutes.WORKOUT &&
            current.workoutId != null &&
            floorStack.size > 1
        ) {
            diveBack()
            return
        }

        val targetLabel = routeLabel(route, workoutId)
        val nextFloor = (floorStack.size + 1).coerceAtMost(MAX_BUILDING_FLOORS)
        val nextEntry = FloorEntry(route = route, label = targetLabel, workoutId = workoutId)
        activeTransition = DiveTransitionRequest(
            id = System.nanoTime(),
            direction = DiveDirection.DIVE_DOWN,
            targetFloor = nextFloor,
            targetLabel = targetLabel,
            onCommitAtBlackout = {
                floorStack = if (floorStack.size >= MAX_BUILDING_FLOORS) {
                    floorStack.dropLast(1) + nextEntry
                } else {
                    floorStack + nextEntry
                }
                aquaViewModel.selectWorkout(if (route == AquaRoutes.WORKOUT) workoutId else null)
            }
        )
    }

    // Automatically dive into a newly created workout session
    LaunchedEffect(selectedWorkoutId) {
        val current = floorStack.last()
        if (selectedWorkoutId != null &&
            current.route == AquaRoutes.WORKOUT &&
            current.workoutId == null &&
            activeTransition == null
        ) {
            diveTo(AquaRoutes.WORKOUT, selectedWorkoutId)
        }
    }

    BackHandler(enabled = currentFloor > 1 && activeTransition == null) {
        diveBack()
    }

    val todayEpoch = LocalDate.now().toEpochDay()
    val workoutsCountToday = (workoutsState as? UiState.Success)?.data?.count { it.dateEpochDay == todayEpoch } ?: 0
    val caloriesToday = (mealsState as? UiState.Success)?.data?.filter { it.dateEpochDay == todayEpoch }?.sumOf { it.calories } ?: 0L
    val notesCount = (notesState as? UiState.Success)?.data?.size ?: 0
    val contextSummary = "$workoutsCountToday workouts today, $caloriesToday kcal logged (goal ${settings.dailyCalorieGoal}), $notesCount notebook entries."

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.statusBars,
            bottomBar = {
                if (!useRail) {
                    UnderwaterDockBar(
                        currentRoute = currentRoute,
                        onSelectRoute = { route -> diveTo(route) }
                    )
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                SubmergedFloorHud(
                    currentFloor = currentFloor,
                    floorLabel = displayedEntry.label,
                    canAscend = currentFloor > 1,
                    showSettingsButton = !useRail && currentRoute != AquaRoutes.SETTINGS,
                    onAscend = { diveBack() },
                    onOpenSettings = { diveTo(AquaRoutes.SETTINGS) }
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    if (useRail) {
                        val soundEngine = LocalAquaSoundEngine.current
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                            modifier = Modifier
                                .fillMaxHeight()
                                .oceanWaveSheet(amplitude = 0.16f)
                        ) {
                            DockDestinations.forEach { dest ->
                                NavigationRailItem(
                                    selected = currentRoute == dest.route,
                                    onClick = {
                                        soundEngine?.playDing()
                                        diveTo(dest.route)
                                    },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.underwaterInteractive(
                                        drownOnClick = true,
                                        testTag = dest.testTag
                                    )
                                )
                            }
                            NavigationRailItem(
                                selected = currentRoute == AquaRoutes.THEME,
                                onClick = {
                                    soundEngine?.playDing()
                                    diveTo(AquaRoutes.THEME)
                                },
                                icon = { Icon(Icons.Rounded.ColorLens, contentDescription = "Theme") },
                                label = { Text("Theme") },
                                modifier = Modifier.underwaterInteractive(
                                    drownOnClick = true,
                                    testTag = "nav_theme_rail"
                                )
                            )
                            NavigationRailItem(
                                selected = currentRoute == AquaRoutes.SETTINGS,
                                onClick = {
                                    soundEngine?.playDing()
                                    diveTo(AquaRoutes.SETTINGS)
                                },
                                icon = { Icon(Icons.Rounded.Settings, contentDescription = "Settings") },
                                label = { Text("Prefs") },
                                modifier = Modifier.underwaterInteractive(
                                    drownOnClick = true,
                                    testTag = "nav_settings_rail"
                                )
                            )
                        }
                    }

                    AquaDiveViewport(
                        activeTransition = activeTransition,
                        onTransitionFinished = { finishedId ->
                            if (activeTransition?.id == finishedId) {
                                activeTransition = null
                            }
                        },
                        modifier = Modifier.weight(1f).fillMaxSize()
                    ) {
                        when (displayedEntry.route) {
                            AquaRoutes.DASHBOARD -> {
                                DashboardScreen(
                                    workoutsState = workoutsState,
                                    mealsState = mealsState,
                                    notesState = notesState,
                                    clockState = clockState,
                                    settings = settings,
                                    userName = userName,
                                    onNavigate = { route -> diveTo(route) }
                                )
                            }
                            AquaRoutes.WORKOUT -> {
                                WorkoutJournalScreen(
                                    workoutsState = workoutsState,
                                    selectedWorkoutId = displayedEntry.workoutId,
                                    exercisesState = exercisesState,
                                    clockState = clockState,
                                    settings = settings,
                                    onSelectWorkout = { id ->
                                        if (id != null) {
                                            diveTo(AquaRoutes.WORKOUT, workoutId = id)
                                        } else {
                                            diveBack()
                                        }
                                    },
                                    onCreateWorkout = aquaViewModel::createWorkout,
                                    onToggleWorkoutCompleted = aquaViewModel::toggleWorkoutCompleted,
                                    onDeleteWorkout = aquaViewModel::deleteWorkout,
                                    onSaveExercise = aquaViewModel::saveExercise,
                                    onStepExerciseSet = aquaViewModel::stepExerciseCompletedSet,
                                    onDeleteExercise = aquaViewModel::deleteExercise,
                                    onStartRestTimer = aquaViewModel::startRestTimer,
                                    onStopRestTimer = aquaViewModel::stopRestTimer
                                )
                            }
                            AquaRoutes.MEALS -> {
                                MealPlannerScreen(
                                    mealsState = mealsState,
                                    settings = settings,
                                    onSaveMeal = aquaViewModel::saveMeal,
                                    onToggleMealCompleted = aquaViewModel::toggleMealCompleted,
                                    onDeleteMeal = aquaViewModel::deleteMeal
                                )
                            }
                            AquaRoutes.CLOCK -> {
                                ClockScreen(
                                    clockState = clockState,
                                    alarmsState = alarmsState,
                                    onToggleStopwatch = aquaViewModel::toggleStopwatch,
                                    onLapStopwatch = aquaViewModel::lapStopwatch,
                                    onResetStopwatch = aquaViewModel::resetStopwatch,
                                    onSetCountdownSeconds = aquaViewModel::setCountdownDurationSeconds,
                                    onToggleCountdown = aquaViewModel::toggleCountdown,
                                    onResetCountdown = aquaViewModel::resetCountdown,
                                    onStartRestTimer = aquaViewModel::startRestTimer,
                                    onStopRestTimer = aquaViewModel::stopRestTimer,
                                    onSaveAlarm = aquaViewModel::saveAlarm,
                                    onToggleAlarm = aquaViewModel::toggleAlarm,
                                    onDeleteAlarm = aquaViewModel::deleteAlarm
                                )
                            }
                            AquaRoutes.NOTEBOOK -> {
                                NotebookScreen(
                                    notesState = notesState,
                                    onSaveNote = aquaViewModel::saveNote,
                                    onToggleReminder = aquaViewModel::toggleNoteReminder,
                                    onDeleteNote = aquaViewModel::deleteNote
                                )
                            }
                            AquaRoutes.NOTEBOOK_PRO -> {
                                NotebookProScreen(
                                    sheetsState = proSheetsState,
                                    selectedSheetId = selectedProSheetId,
                                    rowsState = proRowsState,
                                    onSelectSheet = aquaViewModel::selectProSheet,
                                    onCreateSheet = aquaViewModel::createProSheet,
                                    onUpdateSheet = aquaViewModel::updateProSheet,
                                    onDeleteSheet = aquaViewModel::deleteProSheet,
                                    onSaveRow = aquaViewModel::saveProRow,
                                    onUpdateRowScore = aquaViewModel::updateProRowOppositeScore,
                                    onDeleteRow = aquaViewModel::deleteProRow
                                )
                            }
                            AquaRoutes.GEMINI -> {
                                GeminiAssistantScreen(
                                    messages = geminiMessages,
                                    uiState = geminiUiState,
                                    contextSummary = contextSummary,
                                    onSendMessage = geminiViewModel::sendMessage,
                                    onClearConversation = geminiViewModel::clearConversation
                                )
                            }
                            AquaRoutes.THEME -> {
                                ThemeScreen(
                                    settings = settings,
                                    onSetIconGlassColor = settingsViewModel::setIconGlassColor,
                                    onResetAllColors = settingsViewModel::resetAllIconGlassColors,
                                    onSetGlassColorIntensity = settingsViewModel::setGlassColorIntensity,
                                    onSetAmbientMusicEnabled = settingsViewModel::setAmbientMusicEnabled,
                                    onSetCustomAmbientMusic = settingsViewModel::setCustomAmbientMusic,
                                    onSetAmbientMusicVolume = settingsViewModel::setAmbientMusicVolume,
                                    onSetButtonSoundEnabled = settingsViewModel::setButtonSoundEnabled,
                                    onSetCustomClickSound = settingsViewModel::setCustomClickSound,
                                    onSetButtonSoundVolume = settingsViewModel::setButtonSoundVolume,
                                    onSetClickSoundStyle = settingsViewModel::setClickSoundStyle
                                )
                            }
                            AquaRoutes.SETTINGS -> {
                                SettingsScreen(
                                    settings = settings,
                                    userEmail = userEmail,
                                    onSetThemeMode = settingsViewModel::setThemeMode,
                                    onSetDynamicColor = settingsViewModel::setUseDynamicColor,
                                    onSetUnderwaterIntensity = settingsViewModel::setUnderwaterIntensity,
                                    onSetAmbientCaustics = settingsViewModel::setAmbientCausticsEnabled,
                                    onSetAmbientMusic = settingsViewModel::setAmbientMusicEnabled,
                                    onSetButtonSound = settingsViewModel::setButtonSoundEnabled,
                                    onSetGyroscopeEnabled = settingsViewModel::setGyroscopeEnabled,
                                    onSetUseKilograms = settingsViewModel::setUseKilograms,
                                    onSetCalorieGoal = settingsViewModel::setDailyCalorieGoal,
                                    onSetTimerNotifications = settingsViewModel::setTimerNotificationsEnabled,
                                    onSetTimerVibration = settingsViewModel::setTimerVibrationEnabled,
                                    onOpenThemeStudio = { diveTo(AquaRoutes.THEME) },
                                    onSignOut = {
                                        signOut(credentialManager = credentialManager, scope = scope)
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

@Composable
private fun UnderwaterDockBar(
    currentRoute: String,
    onSelectRoute: (String) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val iconColors = LocalIconGlassColors.current
    val dockGlassAccent = resolveGlassColor("dock_glass", MaterialTheme.colorScheme.primary, iconColors)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .oceanWaveSheet(amplitude = 0.22f)
                .clip(RoundedCornerShape(28.dp))
                .liquidGlassSheen(
                    cornerRadiusDp = 28.dp,
                    accentColor = dockGlassAccent,
                    waveAmplitude = 0.22f
                ),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.44f else 0.56f),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(
                1.2.dp,
                Color.White.copy(alpha = if (isDark) 0.34f else 0.84f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DockDestinations.forEach { dest ->
                    val selected = currentRoute == dest.route
                    val customIconColor = resolveGlassColor(
                        key = dest.route,
                        defaultColor = MaterialTheme.colorScheme.primary,
                        overrides = iconColors
                    )
                    val hasOverride = iconColors.containsKey(dest.route)
                    val tint = when {
                        selected -> customIconColor
                        hasOverride -> customIconColor.copy(alpha = 0.74f)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val dockToken = remember(dest.route) { Any() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .oceanWaveSheet(amplitude = 0.85f, elementToken = dockToken)
                            .clip(RoundedCornerShape(18.dp))
                            .underwaterInteractive(
                                enabled = true,
                                sinkDepthDp = 6.dp,
                                drownOnClick = true,
                                elementToken = dockToken,
                                testTag = dest.testTag,
                                onClick = { onSelectRoute(dest.route) }
                            )
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.label,
                            tint = tint,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = tint,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
