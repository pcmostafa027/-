package com.example.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector

data class GlassIconTarget(
    val key: String,
    val label: String,
    val subtitle: String,
    val icon: ImageVector,
    val defaultColor: Color
)

val AquaRose = Color(0xFFFF6EC7)

val CustomizableGlassIcons: List<GlassIconTarget> = listOf(
    GlassIconTarget("workout", "Workout Journal", "Training & sets tile", Icons.Rounded.FitnessCenter, AquaCyan),
    GlassIconTarget("meals", "Meal Planner", "Nutrition & kcal tile", Icons.Rounded.Restaurant, AquaMint),
    GlassIconTarget("clock", "Clock & Timer", "Alarms & stopwatch tile", Icons.Rounded.AccessTime, AquaAmber),
    GlassIconTarget("notebook", "Notebook", "Notes & reminders tile", Icons.Rounded.EditNote, AquaIndigo),
    GlassIconTarget("notebook_pro", "Notebook Pro", "Excel sheet & photos tile", Icons.Rounded.TableChart, AquaMint),
    GlassIconTarget("gemini", "Gemini AI", "Assistant tile", Icons.Rounded.AutoAwesome, AquaViolet),
    GlassIconTarget("theme", "Theme Studio", "Liquid Glass & audio tile", Icons.Rounded.ColorLens, AquaRose),
    GlassIconTarget("settings", "Settings", "Preferences & gyro tile", Icons.Rounded.Settings, AquaCoral),
    GlassIconTarget("dashboard", "Main OS Dock", "Home dock icon tint", Icons.Rounded.GridView, AquaCyan),
    GlassIconTarget("dock_glass", "Glass Cards & Dock", "Global glass rim & sheen", Icons.Rounded.BlurOn, AquaCyan)
)

val ThemeSwatchPalette: List<Color> = listOf(
    Color(0xFF4CE8E0), // Aqua Cyan
    Color(0xFF00B4D8), // Ocean Sky
    Color(0xFF3A86FF), // Electric Blue
    Color(0xFF7B9CFF), // Periwinkle Indigo
    Color(0xFFB58CFF), // Neon Violet
    Color(0xFFFF6EC7), // Rose Magenta
    Color(0xFFFF4D6D), // Ruby Coral
    Color(0xFFFF7A66), // Sunset Coral
    Color(0xFFFFC15E), // Amber Gold
    Color(0xFFFEE440), // Solar Yellow
    Color(0xFF4EE0A8), // Aqua Mint
    Color(0xFF38B000), // Emerald Reef
    Color(0xFF9EF01A), // Lime Glow
    Color(0xFFE0FBFC), // Crystal Pearl
    Color(0xFF98C1D9), // Mist Steel
    Color(0xFF2EC4B6)  // Deep Lagoon
)

val LocalIconGlassColors = compositionLocalOf<Map<String, Int>> { emptyMap() }
val LocalGlassColorIntensity = compositionLocalOf { 0.24f }

fun resolveGlassColor(
    key: String,
    defaultColor: Color,
    overrides: Map<String, Int>
): Color {
    val customArgb = overrides[key] ?: return defaultColor
    return Color(customArgb)
}

fun Color.toHexLabel(): String {
    val argb = this.toArgb()
    return String.format("#%06X", argb and 0xFFFFFF)
}
