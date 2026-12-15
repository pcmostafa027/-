package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ClickSoundStyle
import com.example.data.SettingsRepository
import com.example.data.ThemeMode
import com.example.data.UserSettings
import com.example.ui.underwater.UnderwaterIntensity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val settings: StateFlow<UserSettings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserSettings()
        )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setUseDynamicColor(enabled) }
    }

    fun setUnderwaterIntensity(intensity: UnderwaterIntensity) {
        viewModelScope.launch { settingsRepository.setUnderwaterIntensity(intensity) }
    }

    fun setAmbientCausticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAmbientCausticsEnabled(enabled) }
    }

    fun setUseKilograms(useKg: Boolean) {
        viewModelScope.launch { settingsRepository.setUseKilograms(useKg) }
    }

    fun setDailyCalorieGoal(goal: Int) {
        viewModelScope.launch { settingsRepository.setDailyCalorieGoal(goal) }
    }

    fun setTimerNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setTimerNotificationsEnabled(enabled) }
    }

    fun setTimerVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setTimerVibrationEnabled(enabled) }
    }

    fun setAmbientMusicEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAmbientMusicEnabled(enabled) }
    }

    fun setButtonSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setButtonSoundEnabled(enabled) }
    }

    fun setGyroscopeEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setGyroscopeEnabled(enabled) }
    }

    fun setIconGlassColor(iconKey: String, argbColor: Int?) {
        viewModelScope.launch { settingsRepository.setIconGlassColor(iconKey, argbColor) }
    }

    fun resetAllIconGlassColors() {
        viewModelScope.launch { settingsRepository.resetAllIconGlassColors() }
    }

    fun setGlassColorIntensity(intensity: Float) {
        viewModelScope.launch { settingsRepository.setGlassColorIntensity(intensity) }
    }

    fun setCustomAmbientMusic(path: String?, displayName: String?) {
        viewModelScope.launch { settingsRepository.setCustomAmbientMusic(path, displayName) }
    }

    fun setAmbientMusicVolume(volume: Float) {
        viewModelScope.launch { settingsRepository.setAmbientMusicVolume(volume) }
    }

    fun setCustomClickSound(path: String?, displayName: String?) {
        viewModelScope.launch { settingsRepository.setCustomClickSound(path, displayName) }
    }

    fun setButtonSoundVolume(volume: Float) {
        viewModelScope.launch { settingsRepository.setButtonSoundVolume(volume) }
    }

    fun setClickSoundStyle(style: ClickSoundStyle) {
        viewModelScope.launch { settingsRepository.setClickSoundStyle(style) }
    }
}
