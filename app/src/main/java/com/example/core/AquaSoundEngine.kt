package com.example.core

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.util.Log
import com.example.R
import com.example.data.ClickSoundStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private const val SOUND_TAG = "AquaSoundEngine"

data class PickedAudioResult(
    val internalPath: String,
    val displayName: String
)

suspend fun copyPickedAudioToInternal(
    context: Context,
    uri: Uri,
    targetBaseName: String
): PickedAudioResult? = withContext(Dispatchers.IO) {
    try {
        val resolver = context.applicationContext.contentResolver
        var displayName = "Custom Audio"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val found = cursor.getString(idx)
                    if (!found.isNullOrBlank()) displayName = found
                }
            }
        }
        val audioDir = File(context.applicationContext.filesDir, "custom_audio")
        if (!audioDir.exists()) audioDir.mkdirs()

        // Remove older file variants for this slot so internal storage never bloats
        audioDir.listFiles()?.forEach { old ->
            if (old.name.startsWith("${targetBaseName}_")) {
                old.delete()
            }
        }
        val ext = displayName.substringAfterLast('.', "").lowercase()
            .takeIf { it.length in 2..5 && it.all(Char::isLetterOrDigit) } ?: "audio"
        val outFile = File(audioDir, "${targetBaseName}_${System.currentTimeMillis()}.$ext")

        resolver.openInputStream(uri)?.use { input ->
            FileOutputStream(outFile).use { output ->
                input.copyTo(output, bufferSize = 16 * 1024)
            }
        } ?: return@withContext null

        if (outFile.length() == 0L) {
            outFile.delete()
            return@withContext null
        }

        PickedAudioResult(
            internalPath = outFile.absolutePath,
            displayName = displayName
        )
    } catch (e: Exception) {
        Log.w(SOUND_TAG, "Failed to import picked audio", e)
        null
    }
}

class AquaSoundEngine(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var soundPool: SoundPool? = null
    private var dingSoundId: Int = 0
    private var dingLoaded: Boolean = false

    private var customClickSoundId: Int = 0
    private var customClickLoaded: Boolean = false
    private var customClickPath: String? = null
    private var customClickUseMediaPlayer: Boolean = false
    private var customClickPlayer: MediaPlayer? = null
    private var customClickStopRunnable: Runnable? = null

    private var musicPlayer: MediaPlayer? = null
    private var musicPrepared: Boolean = false
    private var activeMusicSourceKey: String? = null

    private var musicDesired: Boolean = true
    private var customAmbientPath: String? = null
    private var ambientMusicVolume: Float = 0.35f

    private var inForeground: Boolean = true
    private var buttonSoundEnabled: Boolean = true
    private var buttonSoundVolume: Float = 0.60f
    private var clickSoundStyle: ClickSoundStyle = ClickSoundStyle.CHIME

    init {
        try {
            val sfxAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            soundPool = SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(sfxAttrs)
                .build()
                .apply {
                    setOnLoadCompleteListener { _, sampleId, status ->
                        if (status == 0) {
                            if (sampleId == dingSoundId) {
                                dingLoaded = true
                            } else if (sampleId == customClickSoundId && sampleId != 0) {
                                customClickLoaded = true
                                customClickUseMediaPlayer = false
                            }
                        } else if (sampleId == customClickSoundId && sampleId != 0) {
                            // Fallback to MediaPlayer snippet for formats/sizes SoundPool skips
                            customClickLoaded = false
                            customClickUseMediaPlayer = true
                        }
                    }
                    dingSoundId = load(appContext, R.raw.aqua_ding, 1)
                }
        } catch (e: Exception) {
            Log.w(SOUND_TAG, "Unable to initialize SoundPool", e)
        }
    }

    fun applyAudioSettings(
        ambientMusicEnabled: Boolean,
        customAmbientPath: String?,
        ambientMusicVolume: Float,
        buttonSoundEnabled: Boolean,
        customClickPath: String?,
        buttonSoundVolume: Float,
        clickSoundStyle: ClickSoundStyle
    ) {
        val validAmbient = customAmbientPath?.takeIf { File(it).exists() }
        val validClick = customClickPath?.takeIf { File(it).exists() }

        val ambientSourceChanged = this.customAmbientPath != validAmbient
        this.customAmbientPath = validAmbient
        this.ambientMusicVolume = ambientMusicVolume.coerceIn(0f, 1f)
        this.musicDesired = ambientMusicEnabled

        if (ambientSourceChanged) {
            releaseMusicPlayerOnly()
        } else if (musicPrepared) {
            musicPlayer?.setVolume(this.ambientMusicVolume, this.ambientMusicVolume)
        }
        syncMusicPlayback()

        this.buttonSoundEnabled = buttonSoundEnabled
        this.buttonSoundVolume = buttonSoundVolume.coerceIn(0f, 1f)
        this.clickSoundStyle = clickSoundStyle

        if (this.customClickPath != validClick) {
            updateCustomClickSource(validClick)
        }
    }

    fun setButtonSoundEnabled(enabled: Boolean) {
        buttonSoundEnabled = enabled
    }

    fun setAmbientMusicEnabled(enabled: Boolean) {
        musicDesired = enabled
        syncMusicPlayback()
    }

    fun setForeground(foreground: Boolean) {
        inForeground = foreground
        syncMusicPlayback()
    }

    private fun updateCustomClickSource(path: String?) {
        val prevId = customClickSoundId
        customClickSoundId = 0
        customClickLoaded = false
        customClickUseMediaPlayer = false
        customClickPath = path
        if (prevId != 0) {
            try {
                soundPool?.unload(prevId)
            } catch (_: Exception) {
            }
        }
        releaseCustomClickPlayer()

        if (path != null) {
            val file = File(path)
            if (file.exists()) {
                if (file.length() <= 450_000L) {
                    try {
                        customClickSoundId = soundPool?.load(path, 1) ?: 0
                    } catch (_: Exception) {
                        customClickUseMediaPlayer = true
                    }
                } else {
                    customClickUseMediaPlayer = true
                }
            }
        }
    }

    fun playDing() {
        playClickEffect(pitchScale = clickSoundStyle.pitch)
    }

    fun playDive() {
        playClickEffect(pitchScale = (clickSoundStyle.pitch * 0.72f).coerceIn(0.55f, 1.8f))
    }

    fun playSurface() {
        playClickEffect(pitchScale = (clickSoundStyle.pitch * 1.24f).coerceIn(0.55f, 1.95f))
    }

    private fun playClickEffect(pitchScale: Float) {
        if (!buttonSoundEnabled || buttonSoundVolume <= 0.01f) return
        val vol = buttonSoundVolume.coerceIn(0.02f, 1f)

        val customPath = customClickPath
        if (customPath != null) {
            if (customClickLoaded && customClickSoundId != 0) {
                try {
                    soundPool?.play(customClickSoundId, vol, vol, 1, 0, 1.0f)
                    return
                } catch (e: Exception) {
                    Log.w(SOUND_TAG, "Failed to play custom SoundPool click", e)
                }
            }
            if (customClickUseMediaPlayer) {
                playCustomClickViaMediaPlayer(customPath, vol)
                return
            }
        }

        if (!dingLoaded) return
        try {
            soundPool?.play(dingSoundId, vol, vol, 1, 0, pitchScale)
        } catch (e: Exception) {
            Log.w(SOUND_TAG, "Failed to play ding", e)
        }
    }

    private fun playCustomClickViaMediaPlayer(path: String, vol: Float) {
        try {
            customClickStopRunnable?.let { mainHandler.removeCallbacks(it) }
            val existing = customClickPlayer
            if (existing != null) {
                if (existing.isPlaying) existing.pause()
                existing.seekTo(0)
                existing.setVolume(vol, vol)
                existing.start()
            } else {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val mp = MediaPlayer().apply {
                    setAudioAttributes(attrs)
                    setDataSource(path)
                    setVolume(vol, vol)
                    setOnPreparedListener { prepared ->
                        prepared.start()
                    }
                    prepareAsync()
                }
                customClickPlayer = mp
            }
            val stopTask = Runnable {
                try {
                    if (customClickPlayer?.isPlaying == true) {
                        customClickPlayer?.pause()
                    }
                } catch (_: Exception) {
                }
            }
            customClickStopRunnable = stopTask
            mainHandler.postDelayed(stopTask, 1400L)
        } catch (e: Exception) {
            Log.w(SOUND_TAG, "Custom click MediaPlayer fallback error", e)
        }
    }

    private fun syncMusicPlayback() {
        try {
            val desiredSourceKey = customAmbientPath ?: "__raw_aqua_ambient__"
            if (musicDesired && inForeground && ambientMusicVolume > 0.005f) {
                if (musicPlayer == null || activeMusicSourceKey != desiredSourceKey) {
                    releaseMusicPlayerOnly()
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                    val player = MediaPlayer()
                    player.setAudioAttributes(attrs)
                    val customPath = customAmbientPath
                    if (customPath != null && File(customPath).exists()) {
                        player.setDataSource(customPath)
                    } else {
                        val afd = appContext.resources.openRawResourceFd(R.raw.aqua_ambient)
                        player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                        afd.close()
                    }
                    player.isLooping = true
                    player.setVolume(ambientMusicVolume, ambientMusicVolume)
                    player.setOnPreparedListener { mp ->
                        musicPrepared = true
                        if (musicDesired && inForeground && ambientMusicVolume > 0.005f && !mp.isPlaying) {
                            mp.start()
                        }
                    }
                    player.prepareAsync()
                    musicPlayer = player
                    activeMusicSourceKey = desiredSourceKey
                } else if (musicPrepared) {
                    musicPlayer?.setVolume(ambientMusicVolume, ambientMusicVolume)
                    if (musicPlayer?.isPlaying == false) {
                        musicPlayer?.start()
                    }
                }
            } else {
                if (musicPrepared && musicPlayer?.isPlaying == true) {
                    musicPlayer?.pause()
                }
            }
        } catch (e: Exception) {
            Log.w(SOUND_TAG, "Ambient music sync error", e)
        }
    }

    private fun releaseMusicPlayerOnly() {
        try {
            musicPlayer?.release()
        } catch (_: Exception) {
        }
        musicPlayer = null
        musicPrepared = false
        activeMusicSourceKey = null
    }

    private fun releaseCustomClickPlayer() {
        customClickStopRunnable?.let { mainHandler.removeCallbacks(it) }
        customClickStopRunnable = null
        try {
            customClickPlayer?.release()
        } catch (_: Exception) {
        }
        customClickPlayer = null
    }

    fun release() {
        try {
            soundPool?.release()
            soundPool = null
            releaseCustomClickPlayer()
            releaseMusicPlayerOnly()
        } catch (e: Exception) {
            Log.w(SOUND_TAG, "Error releasing audio resources", e)
        }
    }
}
