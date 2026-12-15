package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.underwater.UnderwaterIntensity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.aquaSettingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "aquaos_settings")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light Reef"),
    DARK("Abyss Dark")
}

enum class ClickSoundStyle(val label: String, val pitch: Float) {
    CHIME("Aqua Chime", 1.0f),
    DROPLET("Water Drop", 1.32f),
    BUBBLE("Deep Bubble", 0.72f),
    CRYSTAL("Crystal High", 1.56f)
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val underwaterIntensity: UnderwaterIntensity = UnderwaterIntensity.BALANCED,
    val ambientCausticsEnabled: Boolean = true,
    val useKilograms: Boolean = true,
    val dailyCalorieGoal: Int = 2200,
    val timerNotificationsEnabled: Boolean = true,
    val timerVibrationEnabled: Boolean = true,
    val ambientMusicEnabled: Boolean = true,
    val buttonSoundEnabled: Boolean = true,
    val gyroscopeEnabled: Boolean = true,
    val iconGlassColors: Map<String, Int> = emptyMap(),
    val glassColorIntensity: Float = 0.24f,
    val customAmbientPath: String? = null,
    val customAmbientName: String? = null,
    val ambientMusicVolume: Float = 0.35f,
    val customClickPath: String? = null,
    val customClickName: String? = null,
    val buttonSoundVolume: Float = 0.60f,
    val clickSoundStyle: ClickSoundStyle = ClickSoundStyle.CHIME
)

class SettingsRepository(private val context: Context) {
    private val dataStore = context.applicationContext.aquaSettingsDataStore

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val UNDERWATER_INTENSITY = stringPreferencesKey("underwater_intensity")
        val AMBIENT_CAUSTICS = booleanPreferencesKey("ambient_caustics")
        val USE_KG = booleanPreferencesKey("use_kg")
        val CALORIE_GOAL = intPreferencesKey("calorie_goal")
        val TIMER_NOTIFICATIONS = booleanPreferencesKey("timer_notifications")
        val TIMER_VIBRATION = booleanPreferencesKey("timer_vibration")
        val AMBIENT_MUSIC = booleanPreferencesKey("ambient_music")
        val BUTTON_SOUND = booleanPreferencesKey("button_sound")
        val GYROSCOPE_ENABLED = booleanPreferencesKey("gyroscope_enabled")
        val ICON_GLASS_COLORS = stringPreferencesKey("icon_glass_colors")
        val GLASS_COLOR_INTENSITY = floatPreferencesKey("glass_color_intensity")
        val CUSTOM_AMBIENT_PATH = stringPreferencesKey("custom_ambient_path")
        val CUSTOM_AMBIENT_NAME = stringPreferencesKey("custom_ambient_name")
        val AMBIENT_MUSIC_VOLUME = floatPreferencesKey("ambient_music_volume")
        val CUSTOM_CLICK_PATH = stringPreferencesKey("custom_click_path")
        val CUSTOM_CLICK_NAME = stringPreferencesKey("custom_click_name")
        val BUTTON_SOUND_VOLUME = floatPreferencesKey("button_sound_volume")
        val CLICK_SOUND_STYLE = stringPreferencesKey("click_sound_style")
    }

    private fun decodeColorMap(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        val result = linkedMapOf<String, Int>()
        raw.split(';').forEach { entry ->
            val idx = entry.indexOf('=')
            if (idx > 0 && idx < entry.length - 1) {
                val key = entry.substring(0, idx)
                val argb = entry.substring(idx + 1).toIntOrNull()
                if (argb != null) result[key] = argb
            }
        }
        return result
    }

    private fun encodeColorMap(map: Map<String, Int>): String =
        map.entries.joinToString(";") { "${it.key}=${it.value}" }

    val settingsFlow: Flow<UserSettings> = dataStore.data.map { prefs ->
        UserSettings(
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] } ?: ThemeMode.SYSTEM,
            useDynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            underwaterIntensity = UnderwaterIntensity.entries.firstOrNull { it.name == prefs[Keys.UNDERWATER_INTENSITY] }
                ?: UnderwaterIntensity.BALANCED,
            ambientCausticsEnabled = prefs[Keys.AMBIENT_CAUSTICS] ?: true,
            useKilograms = prefs[Keys.USE_KG] ?: true,
            dailyCalorieGoal = prefs[Keys.CALORIE_GOAL] ?: 2200,
            timerNotificationsEnabled = prefs[Keys.TIMER_NOTIFICATIONS] ?: true,
            timerVibrationEnabled = prefs[Keys.TIMER_VIBRATION] ?: true,
            ambientMusicEnabled = prefs[Keys.AMBIENT_MUSIC] ?: true,
            buttonSoundEnabled = prefs[Keys.BUTTON_SOUND] ?: true,
            gyroscopeEnabled = prefs[Keys.GYROSCOPE_ENABLED] ?: true,
            iconGlassColors = decodeColorMap(prefs[Keys.ICON_GLASS_COLORS]),
            glassColorIntensity = (prefs[Keys.GLASS_COLOR_INTENSITY] ?: 0.24f).coerceIn(0.05f, 0.70f),
            customAmbientPath = prefs[Keys.CUSTOM_AMBIENT_PATH]?.takeIf { it.isNotBlank() },
            customAmbientName = prefs[Keys.CUSTOM_AMBIENT_NAME]?.takeIf { it.isNotBlank() },
            ambientMusicVolume = (prefs[Keys.AMBIENT_MUSIC_VOLUME] ?: 0.35f).coerceIn(0f, 1f),
            customClickPath = prefs[Keys.CUSTOM_CLICK_PATH]?.takeIf { it.isNotBlank() },
            customClickName = prefs[Keys.CUSTOM_CLICK_NAME]?.takeIf { it.isNotBlank() },
            buttonSoundVolume = (prefs[Keys.BUTTON_SOUND_VOLUME] ?: 0.60f).coerceIn(0f, 1f),
            clickSoundStyle = ClickSoundStyle.entries.firstOrNull { it.name == prefs[Keys.CLICK_SOUND_STYLE] }
                ?: ClickSoundStyle.CHIME
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setUnderwaterIntensity(intensity: UnderwaterIntensity) {
        dataStore.edit { it[Keys.UNDERWATER_INTENSITY] = intensity.name }
    }

    suspend fun setAmbientCausticsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AMBIENT_CAUSTICS] = enabled }
    }

    suspend fun setUseKilograms(useKg: Boolean) {
        dataStore.edit { it[Keys.USE_KG] = useKg }
    }

    suspend fun setDailyCalorieGoal(goal: Int) {
        dataStore.edit { it[Keys.CALORIE_GOAL] = goal.coerceIn(800, 6000) }
    }

    suspend fun setTimerNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.TIMER_NOTIFICATIONS] = enabled }
    }

    suspend fun setTimerVibrationEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.TIMER_VIBRATION] = enabled }
    }

    suspend fun setAmbientMusicEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AMBIENT_MUSIC] = enabled }
    }

    suspend fun setButtonSoundEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.BUTTON_SOUND] = enabled }
    }

    suspend fun setGyroscopeEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.GYROSCOPE_ENABLED] = enabled }
    }

    suspend fun setIconGlassColor(iconKey: String, argbColor: Int?) {
        dataStore.edit { prefs ->
            val current = decodeColorMap(prefs[Keys.ICON_GLASS_COLORS]).toMutableMap()
            if (argbColor == null) {
                current.remove(iconKey)
            } else {
                current[iconKey] = argbColor
            }
            if (current.isEmpty()) {
                prefs.remove(Keys.ICON_GLASS_COLORS)
            } else {
                prefs[Keys.ICON_GLASS_COLORS] = encodeColorMap(current)
            }
        }
    }

    suspend fun resetAllIconGlassColors() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.ICON_GLASS_COLORS)
            prefs.remove(Keys.GLASS_COLOR_INTENSITY)
        }
    }

    suspend fun setGlassColorIntensity(intensity: Float) {
        dataStore.edit { it[Keys.GLASS_COLOR_INTENSITY] = intensity.coerceIn(0.05f, 0.70f) }
    }

    suspend fun setCustomAmbientMusic(path: String?, displayName: String?) {
        dataStore.edit { prefs ->
            if (path.isNullOrBlank()) {
                prefs.remove(Keys.CUSTOM_AMBIENT_PATH)
                prefs.remove(Keys.CUSTOM_AMBIENT_NAME)
            } else {
                prefs[Keys.CUSTOM_AMBIENT_PATH] = path
                prefs[Keys.CUSTOM_AMBIENT_NAME] = displayName ?: "Custom Track"
                prefs[Keys.AMBIENT_MUSIC] = true
            }
        }
    }

    suspend fun setAmbientMusicVolume(volume: Float) {
        dataStore.edit { it[Keys.AMBIENT_MUSIC_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setCustomClickSound(path: String?, displayName: String?) {
        dataStore.edit { prefs ->
            if (path.isNullOrBlank()) {
                prefs.remove(Keys.CUSTOM_CLICK_PATH)
                prefs.remove(Keys.CUSTOM_CLICK_NAME)
            } else {
                prefs[Keys.CUSTOM_CLICK_PATH] = path
                prefs[Keys.CUSTOM_CLICK_NAME] = displayName ?: "Custom Click"
                prefs[Keys.BUTTON_SOUND] = true
            }
        }
    }

    suspend fun setButtonSoundVolume(volume: Float) {
        dataStore.edit { it[Keys.BUTTON_SOUND_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setClickSoundStyle(style: ClickSoundStyle) {
        dataStore.edit { it[Keys.CLICK_SOUND_STYLE] = style.name }
    }
}
