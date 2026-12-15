package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.copyPickedAudioToInternal
import com.example.data.ClickSoundStyle
import com.example.data.UserSettings
import com.example.ui.theme.AquaCyan
import com.example.ui.theme.AquaMint
import com.example.ui.theme.AquaRose
import com.example.ui.theme.CustomizableGlassIcons
import com.example.ui.theme.GlassIconTarget
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ThemeSwatchPalette
import com.example.ui.theme.resolveGlassColor
import com.example.ui.theme.toHexLabel
import com.example.ui.underwater.LocalAquaSoundEngine
import com.example.ui.underwater.UnderwaterActionPill
import com.example.ui.underwater.UnderwaterAppTile
import com.example.ui.underwater.UnderwaterCard
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeScreen(
    settings: UserSettings,
    onSetIconGlassColor: (String, Int?) -> Unit,
    onResetAllColors: () -> Unit,
    onSetGlassColorIntensity: (Float) -> Unit,
    onSetAmbientMusicEnabled: (Boolean) -> Unit,
    onSetCustomAmbientMusic: (String?, String?) -> Unit,
    onSetAmbientMusicVolume: (Float) -> Unit,
    onSetButtonSoundEnabled: (Boolean) -> Unit,
    onSetCustomClickSound: (String?, String?) -> Unit,
    onSetButtonSoundVolume: (Float) -> Unit,
    onSetClickSoundStyle: (ClickSoundStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val soundEngine = LocalAquaSoundEngine.current

    var selectedIconKey by remember { mutableStateOf(CustomizableGlassIcons.first().key) }
    val selectedTarget = remember(selectedIconKey) {
        CustomizableGlassIcons.firstOrNull { it.key == selectedIconKey } ?: CustomizableGlassIcons.first()
    }
    val activeColor = remember(selectedTarget, settings.iconGlassColors) {
        resolveGlassColor(selectedTarget.key, selectedTarget.defaultColor, settings.iconGlassColors)
    }

    var hsvHue by remember { mutableFloatStateOf(180f) }
    var hsvSat by remember { mutableFloatStateOf(0.8f) }
    var hsvVal by remember { mutableFloatStateOf(0.9f) }

    LaunchedEffect(selectedTarget.key, activeColor) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(activeColor.toArgb(), hsv)
        hsvHue = hsv[0]
        hsvSat = hsv[1]
        hsvVal = hsv[2]
    }

    var audioStatusNote by remember { mutableStateOf<String?>(null) }

    val ambientAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                audioStatusNote = "Importing background music..."
                val imported = copyPickedAudioToInternal(context, uri, "ambient_bg")
                if (imported != null) {
                    onSetCustomAmbientMusic(imported.internalPath, imported.displayName)
                    audioStatusNote = "Background music set to ${imported.displayName}"
                } else {
                    audioStatusNote = "Could not read selected audio file"
                }
            }
        }
    }

    val clickAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                audioStatusNote = "Importing click sound..."
                val imported = copyPickedAudioToInternal(context, uri, "click_sfx")
                if (imported != null) {
                    onSetCustomClickSound(imported.internalPath, imported.displayName)
                    audioStatusNote = "Click sound set to ${imported.displayName}"
                } else {
                    audioStatusNote = "Could not read selected click audio"
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        item {
            Column(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Theme Studio",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Customize every Liquid Glass icon color, background music & tap sounds",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    UnderwaterActionPill(
                        label = "Reset All",
                        icon = Icons.Rounded.RestartAlt,
                        accentColor = AquaRose,
                        testTag = "theme_reset_all_colors",
                        onClick = onResetAllColors
                    )
                }
            }
        }

        // Section 1: Per-Icon Liquid Glass Color Customizer
        item {
            Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                UnderwaterCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.ColorLens, contentDescription = null, tint = activeColor)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Liquid Glass Icon Colors",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Text(
                            text = activeColor.toHexLabel(),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = activeColor
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tap any icon below to set its own custom Liquid Glass tint & glowing rim",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Horizontal Icon Selector Strip
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(CustomizableGlassIcons, key = { it.key }) { target ->
                            val itemColor = resolveGlassColor(
                                key = target.key,
                                defaultColor = target.defaultColor,
                                overrides = settings.iconGlassColors
                            )
                            val isSelected = target.key == selectedTarget.key
                            IconTargetChip(
                                target = target,
                                currentColor = itemColor,
                                selected = isSelected,
                                onClick = {
                                    soundEngine?.playDing()
                                    selectedIconKey = target.key
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Live Liquid Glass Preview of Selected Icon
                    UnderwaterAppTile(
                        title = selectedTarget.label,
                        subtitle = selectedTarget.subtitle,
                        icon = selectedTarget.icon,
                        accentColor = activeColor,
                        badgeText = if (settings.iconGlassColors.containsKey(selectedTarget.key)) "Custom" else "Default",
                        drownOnClick = false,
                        onClick = {},
                        testTag = "theme_preview_tile",
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Curated Vibrant Color Swatches
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ThemeSwatchPalette.forEachIndexed { idx, swatch ->
                            val isChosen = swatch.toArgb() == activeColor.toArgb()
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        width = if (isChosen) 3.dp else 1.dp,
                                        color = if (isChosen) Color.White else Color.White.copy(alpha = 0.45f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        soundEngine?.playDing()
                                        onSetIconGlassColor(selectedTarget.key, swatch.toArgb())
                                    }
                                    .testTag("theme_swatch_$idx"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isChosen) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected color",
                                        tint = Color.Black.copy(alpha = 0.78f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Custom Hue + Saturation + Brightness Fine-Tuning Sliders
                    Text(
                        text = "Custom Hue & Glow",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Red, Color.Yellow, Color.Green,
                                        Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                                    )
                                )
                            )
                    )
                    Slider(
                        value = hsvHue,
                        onValueChange = { newHue ->
                            hsvHue = newHue
                            val argb = android.graphics.Color.HSVToColor(floatArrayOf(hsvHue, hsvSat, hsvVal))
                            onSetIconGlassColor(selectedTarget.key, argb)
                        },
                        valueRange = 0f..360f,
                        colors = SliderDefaults.colors(
                            thumbColor = activeColor,
                            activeTrackColor = activeColor
                        ),
                        modifier = Modifier.testTag("theme_hue_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Vivid ${(hsvSat * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Slider(
                                value = hsvSat,
                                onValueChange = { newSat ->
                                    hsvSat = newSat
                                    val argb = android.graphics.Color.HSVToColor(floatArrayOf(hsvHue, hsvSat, hsvVal))
                                    onSetIconGlassColor(selectedTarget.key, argb)
                                },
                                valueRange = 0.1f..1f
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Glow ${(hsvVal * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Slider(
                                value = hsvVal,
                                onValueChange = { newVal ->
                                    hsvVal = newVal
                                    val argb = android.graphics.Color.HSVToColor(floatArrayOf(hsvHue, hsvSat, hsvVal))
                                    onSetIconGlassColor(selectedTarget.key, argb)
                                },
                                valueRange = 0.35f..1f
                            )
                        }
                    }

                    // Glass Tint Depth Slider + Single Icon Reset
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Glass Color Depth ${(settings.glassColorIntensity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge
                        )
                        if (settings.iconGlassColors.containsKey(selectedTarget.key)) {
                            TextButton(
                                onClick = {
                                    soundEngine?.playDing()
                                    onSetIconGlassColor(selectedTarget.key, null)
                                }
                            ) {
                                Text("Reset Icon")
                            }
                        }
                    }
                    Slider(
                        value = settings.glassColorIntensity,
                        onValueChange = onSetGlassColorIntensity,
                        valueRange = 0.05f..0.70f,
                        modifier = Modifier.testTag("theme_glass_depth_slider")
                    )
                }
            }
        }

        // Section 2: Background Music Studio
        item {
            Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                UnderwaterCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = AquaCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Background Music",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = settings.customAmbientName?.let { "Custom: $it" }
                                        ?: "Ocean Ambient (Built-in)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AquaCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Switch(
                            checked = settings.ambientMusicEnabled,
                            onCheckedChange = { enabled ->
                                soundEngine?.playDing()
                                onSetAmbientMusicEnabled(enabled)
                            },
                            modifier = Modifier.testTag("theme_ambient_music_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Music Volume: ${(settings.ambientMusicVolume * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = settings.ambientMusicVolume,
                        onValueChange = onSetAmbientMusicVolume,
                        valueRange = 0f..1f,
                        modifier = Modifier.testTag("theme_ambient_volume_slider")
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        UnderwaterActionPill(
                            label = "Choose Music",
                            icon = Icons.Rounded.AudioFile,
                            selected = true,
                            accentColor = AquaCyan,
                            testTag = "theme_pick_ambient_music",
                            onClick = { ambientAudioPicker.launch(arrayOf("audio/*")) },
                            modifier = Modifier.weight(1f)
                        )
                        if (settings.customAmbientPath != null) {
                            UnderwaterActionPill(
                                label = "Default Ocean",
                                icon = Icons.Rounded.RestartAlt,
                                accentColor = AquaMint,
                                testTag = "theme_reset_ambient_music",
                                onClick = { onSetCustomAmbientMusic(null, null) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Section 3: Click & Tap Sound Studio
        item {
            Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                UnderwaterCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = AquaMint)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Button & Menu Click Sound",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = settings.customClickName?.let { "Custom: $it" }
                                        ?: "Preset: ${settings.clickSoundStyle.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AquaMint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Switch(
                            checked = settings.buttonSoundEnabled,
                            onCheckedChange = { enabled ->
                                soundEngine?.setButtonSoundEnabled(enabled)
                                onSetButtonSoundEnabled(enabled)
                                if (enabled) soundEngine?.playDing()
                            },
                            modifier = Modifier.testTag("theme_click_sound_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Built-in Sound Style",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ClickSoundStyle.entries.forEach { style ->
                            val isSelected = settings.customClickPath == null && settings.clickSoundStyle == style
                            UnderwaterActionPill(
                                label = style.label,
                                icon = Icons.Rounded.GraphicEq,
                                selected = isSelected,
                                accentColor = AquaMint,
                                testTag = "theme_click_style_${style.name.lowercase()}",
                                onClick = {
                                    if (settings.customClickPath != null) {
                                        onSetCustomClickSound(null, null)
                                    }
                                    onSetClickSoundStyle(style)
                                    soundEngine?.applyAudioSettings(
                                        ambientMusicEnabled = settings.ambientMusicEnabled,
                                        customAmbientPath = settings.customAmbientPath,
                                        ambientMusicVolume = settings.ambientMusicVolume,
                                        buttonSoundEnabled = true,
                                        customClickPath = null,
                                        buttonSoundVolume = settings.buttonSoundVolume,
                                        clickSoundStyle = style
                                    )
                                    soundEngine?.playDing()
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Click Volume: ${(settings.buttonSoundVolume * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = settings.buttonSoundVolume,
                        onValueChange = onSetButtonSoundVolume,
                        valueRange = 0f..1f,
                        modifier = Modifier.testTag("theme_click_volume_slider")
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UnderwaterActionPill(
                            label = "Choose Sound",
                            icon = Icons.Rounded.AudioFile,
                            selected = settings.customClickPath != null,
                            accentColor = AquaMint,
                            testTag = "theme_pick_click_sound",
                            onClick = { clickAudioPicker.launch(arrayOf("audio/*")) },
                            modifier = Modifier.weight(1f)
                        )
                        UnderwaterActionPill(
                            label = "Test Tap",
                            icon = Icons.Rounded.PlayArrow,
                            accentColor = AquaCyan,
                            testTag = "theme_test_click_sound",
                            onClick = { soundEngine?.playDing() },
                            modifier = Modifier.weight(0.85f)
                        )
                    }

                    if (settings.customClickPath != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = { onSetCustomClickSound(null, null) },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Reset Click Sound to Built-in")
                        }
                    }

                    audioStatusNote?.let { note ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = AquaCyan
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IconTargetChip(
    target: GlassIconTarget,
    currentColor: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("theme_icon_target_${target.key}"),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) currentColor.copy(alpha = 0.24f)
        else MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
        border = BorderStroke(
            width = if (selected) 1.8.dp else 1.dp,
            color = if (selected) currentColor else currentColor.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier
                .width(86.dp)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(currentColor.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = target.icon,
                    contentDescription = target.label,
                    tint = currentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = target.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
