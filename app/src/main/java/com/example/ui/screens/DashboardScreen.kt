package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.MealEntry
import com.example.data.NoteCategory
import com.example.data.NoteEntry
import com.example.data.UiState
import com.example.data.UserSettings
import com.example.data.WorkoutSession
import com.example.ui.theme.AquaAmber
import com.example.ui.theme.AquaCoral
import com.example.ui.theme.AquaCyan
import com.example.ui.theme.AquaIndigo
import com.example.ui.theme.AquaMint
import com.example.ui.theme.AquaRose
import com.example.ui.theme.AquaViolet
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.resolveGlassColor
import com.example.ui.underwater.UnderwaterAppTile
import com.example.ui.underwater.UnderwaterCard
import com.example.viewmodel.ClockTimerState
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class OsModuleItem(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val badge: String?,
    val testTag: String
)

@Composable
fun DashboardScreen(
    workoutsState: UiState<List<WorkoutSession>>,
    mealsState: UiState<List<MealEntry>>,
    notesState: UiState<List<NoteEntry>>,
    clockState: ClockTimerState,
    settings: UserSettings,
    userName: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    val todayEpoch = today.toEpochDay()
    val formattedDate = remember(today) {
        today.format(DateTimeFormatter.ofPattern("EEEE, MMM d"))
    }
    val clockTimeBadge = remember(clockState.restRunning, clockState.restRemainingSeconds) {
        if (clockState.restRunning) "Rest ${clockState.restRemainingSeconds}s" else "Open"
    }

    val workouts = (workoutsState as? UiState.Success)?.data.orEmpty()
    val meals = (mealsState as? UiState.Success)?.data.orEmpty()
    val notes = (notesState as? UiState.Success)?.data.orEmpty()

    val todayWorkouts = remember(workouts, todayEpoch) { workouts.count { it.dateEpochDay == todayEpoch } }
    val completedWorkouts = remember(workouts) { workouts.count { it.completed } }
    val todayCalories = remember(meals, todayEpoch) { meals.filter { it.dateEpochDay == todayEpoch }.sumOf { it.calories }.toInt() }
    val todayMealsCount = remember(meals, todayEpoch) { meals.count { it.dateEpochDay == todayEpoch } }
    val pendingReminders = remember(notes) { notes.count { it.categoryEnum() == NoteCategory.REMINDER && !it.reminderCompleted } }

    val customColors = settings.iconGlassColors
    val geminiAccent = remember(customColors) { resolveGlassColor("gemini", AquaViolet, customColors) }

    val modules = remember(
        completedWorkouts, todayWorkouts, workouts.size,
        todayCalories, settings.dailyCalorieGoal, todayMealsCount,
        clockState.restRunning, clockState.restRemainingSeconds, clockTimeBadge,
        pendingReminders, notes.size, settings.underwaterIntensity, customColors
    ) {
        listOf(
            OsModuleItem(
                route = "workout",
                title = "Workout Journal",
                subtitle = "$completedWorkouts sessions done",
                icon = Icons.Rounded.FitnessCenter,
                accent = resolveGlassColor("workout", AquaCyan, customColors),
                badge = if (todayWorkouts > 0) "$todayWorkouts today" else "${workouts.size} total",
                testTag = "tile_workout_journal"
            ),
            OsModuleItem(
                route = "meals",
                title = "Meal Planner",
                subtitle = "$todayCalories / ${settings.dailyCalorieGoal} kcal",
                icon = Icons.Rounded.Restaurant,
                accent = resolveGlassColor("meals", AquaMint, customColors),
                badge = "$todayMealsCount meals",
                testTag = "tile_meal_planner"
            ),
            OsModuleItem(
                route = "clock",
                title = "Clock & Timer",
                subtitle = if (clockState.restRunning) "Rest ${clockState.restRemainingSeconds}s" else "Stopwatch & Alarms",
                icon = Icons.Rounded.AccessTime,
                accent = resolveGlassColor("clock", AquaAmber, customColors),
                badge = clockTimeBadge,
                testTag = "tile_clock"
            ),
            OsModuleItem(
                route = "notebook",
                title = "Notebook",
                subtitle = "$pendingReminders open reminders",
                icon = Icons.Rounded.EditNote,
                accent = resolveGlassColor("notebook", AquaIndigo, customColors),
                badge = "${notes.size} notes",
                testTag = "tile_notebook"
            ),
            OsModuleItem(
                route = "notebook_pro",
                title = "Notebook Pro",
                subtitle = "Excel sheets, photos & ★",
                icon = Icons.Rounded.TableChart,
                accent = resolveGlassColor("notebook_pro", AquaMint, customColors),
                badge = "Excel",
                testTag = "tile_notebook_pro"
            ),
            OsModuleItem(
                route = "gemini",
                title = "Gemini AI",
                subtitle = "Personal OS assistant",
                icon = Icons.Rounded.AutoAwesome,
                accent = geminiAccent,
                badge = "Live",
                testTag = "tile_gemini_assistant"
            ),
            OsModuleItem(
                route = "theme",
                title = "Theme",
                subtitle = "Glass colors & audio",
                icon = Icons.Rounded.ColorLens,
                accent = resolveGlassColor("theme", AquaRose, customColors),
                badge = "Studio",
                testTag = "tile_theme_studio"
            ),
            OsModuleItem(
                route = "settings",
                title = "Settings",
                subtitle = "Shaders, gyro & units",
                icon = Icons.Rounded.Settings,
                accent = resolveGlassColor("settings", AquaCoral, customColors),
                badge = settings.underwaterIntensity.label,
                testTag = "tile_settings"
            )
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                // Top OS Status Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.WaterDrop,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "MY FITNESS LIFE",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (!userName.isNullOrBlank()) "Hello, ${userName.substringBefore(" ")}" else "Personal Dashboard",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Isolated Live Digital Clock Chip (prevents whole-screen 1Hz recomposition)
                    LiveDashboardClockChip(onClick = { onNavigate("clock") })
                }
            }
        }

        // Active Workout Rest Timer Pill (when running)
        if (clockState.restRunning) {
            item {
                Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                    UnderwaterCard(
                        onClick = { onNavigate("clock") },
                        drownOnClick = true,
                        testTag = "dashboard_rest_banner",
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = "Rest timer",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = clockState.restLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Tap to view timer",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                                    )
                                }
                            }
                            Text(
                                text = "${clockState.restRemainingSeconds}s",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Daily Telemetry Overview Card
        item {
            Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                val calProgress = (todayCalories.toFloat() / settings.dailyCalorieGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
                UnderwaterCard(
                    onClick = { onNavigate("meals") },
                    drownOnClick = true,
                    testTag = "dashboard_daily_summary_card"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Today's Balance",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$todayCalories of ${settings.dailyCalorieGoal} kcal • $todayWorkouts workouts • $pendingReminders reminders",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { calProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }

        // OS Application Grid
        item {
            BoxWithConstraints(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                val columns = if (maxWidth >= 560.dp) 3 else 2
                val rows = modules.chunked(columns)
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            rowItems.forEach { item ->
                                UnderwaterAppTile(
                                    title = item.title,
                                    subtitle = item.subtitle,
                                    icon = item.icon,
                                    accentColor = item.accent,
                                    badgeText = item.badge,
                                    onClick = { onNavigate(item.route) },
                                    testTag = item.testTag,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Quick Gemini Launch Bar
        item {
            Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                UnderwaterCard(
                    onClick = { onNavigate("gemini") },
                    drownOnClick = true,
                    testTag = "dashboard_gemini_quick_card"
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
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(geminiAccent.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = geminiAccent
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Ask Gemini Assistant",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Generate workouts, meal plans & daily briefings",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .testTag("dashboard_open_gemini_pill")
                                .clip(RoundedCornerShape(18.dp))
                                .background(geminiAccent.copy(alpha = 0.24f))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "Open",
                                style = MaterialTheme.typography.labelLarge,
                                color = geminiAccent,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveDashboardClockChip(onClick: () -> Unit) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val currentTime = remember(nowMillis / 1000L) {
        LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
    }
    val currentSeconds = remember(nowMillis / 1000L) {
        LocalTime.now().format(DateTimeFormatter.ofPattern("ss"))
    }
    UnderwaterCard(
        onClick = onClick,
        drownOnClick = true,
        testTag = "dashboard_clock_chip",
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = currentTime,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = currentSeconds,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
    }
}
