package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.clock.AquaNotifier
import com.example.data.ThemeMode
import com.example.data.UserSettings
import com.example.ui.theme.AquaCoral
import com.example.ui.theme.AquaCyan
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.underwater.LocalAquaSoundEngine
import com.example.ui.underwater.UnderwaterActionPill
import com.example.ui.underwater.UnderwaterCard
import com.example.ui.underwater.UnderwaterIntensity

@Composable
fun SettingsScreen(
    settings: UserSettings,
    userEmail: String?,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetUnderwaterIntensity: (UnderwaterIntensity) -> Unit,
    onSetAmbientCaustics: (Boolean) -> Unit,
    onSetAmbientMusic: (Boolean) -> Unit,
    onSetButtonSound: (Boolean) -> Unit,
    onSetGyroscopeEnabled: (Boolean) -> Unit,
    onSetUseKilograms: (Boolean) -> Unit,
    onSetCalorieGoal: (Int) -> Unit,
    onSetTimerNotifications: (Boolean) -> Unit,
    onSetTimerVibration: (Boolean) -> Unit,
    onOpenThemeStudio: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val soundEngine = LocalAquaSoundEngine.current
    var hasNotifPerm by remember { mutableStateOf(AquaNotifier.hasNotificationPermission(context)) }
    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "My Fitness Life visual shaders, theme, units & account",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Underwater Shader Engine Controls + Interactive Calibration Card
        item {
            Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                UnderwaterCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Water, contentDescription = null, tint = AquaCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Underwater Shader Engine", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        UnderwaterIntensity.entries.forEach { level ->
                            UnderwaterActionPill(
                                label = level.label,
                                selected = settings.underwaterIntensity == level,
                                accentColor = AquaCyan,
                                testTag = "shader_intensity_${level.name.lowercase()}",
                                onClick = { onSetUnderwaterIntensity(level) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Ambient Caustic Rays", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "GPU-accelerated drifting underwater light",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.ambientCausticsEnabled,
                            onCheckedChange = onSetAmbientCaustics
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ScreenRotation,
                                contentDescription = null,
                                tint = AquaCyan
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Gyroscope Motion & Tilt", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Tilt phone to float Liquid Glass menus & water light",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.gyroscopeEnabled,
                            onCheckedChange = { enabled ->
                                soundEngine?.playDing()
                                onSetGyroscopeEnabled(enabled)
                            },
                            modifier = Modifier.testTag("settings_gyroscope_toggle")
                        )
                    }
                }
            }
        }

        // Interactive Shader Press & Hold Test Surface
        item {
            Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                UnderwaterCard(
                    onClick = {},
                    testTag = "shader_calibration_card",
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Press & Hold Refraction Pad", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Hold anywhere on this card to feel it sink downward with GPU refraction, then release to float back.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // Audio & Ambience
        item {
            Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                UnderwaterCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = AquaCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Audio & Ambience", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Gentle Ambient Music", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Soft underwater soundscape in the background",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.ambientMusicEnabled,
                            onCheckedChange = { enabled ->
                                soundEngine?.playDing()
                                onSetAmbientMusic(enabled)
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Button Ding Sound", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Crystalline chime when tapping buttons & cards",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.buttonSoundEnabled,
                            onCheckedChange = { enabled ->
                                soundEngine?.setButtonSoundEnabled(enabled)
                                if (enabled) soundEngine?.playDing()
                                onSetButtonSound(enabled)
                            }
                        )
                    }
                }
            }
        }

        // Theme & Material You
        item {
            Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                UnderwaterCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Theme & Material You", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEach { mode ->
                            UnderwaterActionPill(
                                label = mode.label,
                                selected = settings.themeMode == mode,
                                testTag = "theme_mode_${mode.name.lowercase()}",
                                onClick = { onSetThemeMode(mode) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Material You Dynamic Color", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Match wallpaper accent palette",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.useDynamicColor,
                                onCheckedChange = onSetDynamicColor
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    UnderwaterActionPill(
                        label = "Open Theme Studio (Icon Colors & Audio)",
                        icon = Icons.Rounded.ColorLens,
                        selected = true,
                        accentColor = MaterialTheme.colorScheme.primary,
                        drownOnClick = true,
                        testTag = "settings_open_theme_studio",
                        onClick = onOpenThemeStudio,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Units & Nutrition Targets
        item {
            Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                UnderwaterCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Fitness & Nutrition", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        UnderwaterActionPill(
                            label = "Kilograms (kg)",
                            selected = settings.useKilograms,
                            onClick = { onSetUseKilograms(true) },
                            modifier = Modifier.weight(1f)
                        )
                        UnderwaterActionPill(
                            label = "Pounds (lbs)",
                            selected = !settings.useKilograms,
                            onClick = { onSetUseKilograms(false) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Daily Calorie Goal", style = MaterialTheme.typography.bodyLarge)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onSetCalorieGoal(settings.dailyCalorieGoal - 100) }) { Text("-100") }
                            Text(
                                text = "${settings.dailyCalorieGoal}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                            )
                            TextButton(onClick = { onSetCalorieGoal(settings.dailyCalorieGoal + 100) }) { Text("+100") }
                        }
                    }
                }
            }
        }

        // Notifications & Alarms
        item {
            Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                UnderwaterCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Notifications & Haptics", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("System notification permission", style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                Text("Grant")
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rest & countdown alerts", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = settings.timerNotificationsEnabled, onCheckedChange = onSetTimerNotifications)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Timer vibration feedback", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = settings.timerVibrationEnabled, onCheckedChange = onSetTimerVibration)
                    }
                }
            }
        }

        // Account & Sign Out
        item {
            Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                UnderwaterCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Google Account", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = userEmail ?: "Signed in",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        UnderwaterActionPill(
                            label = "Sign Out",
                            icon = Icons.AutoMirrored.Rounded.Logout,
                            selected = true,
                            accentColor = AquaCoral,
                            testTag = "sign_out_button",
                            onClick = onSignOut
                        )
                    }
                }
            }
        }
    }
}
