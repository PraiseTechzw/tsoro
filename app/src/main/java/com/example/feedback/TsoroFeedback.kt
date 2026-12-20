package com.example.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

/**
 * 100% offline low-latency Android SoundPool + HD Haptics engine.
 * Synthesizes multi-variant carved wooden click, soapstone pebble sliding, and
 * pit-clack WAVs into app cache at startup for responsive, polyphonic neumorphic feedback.
 */
class TsoroFeedback(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var soundPool: SoundPool? = null
    private val loadedIds = ConcurrentHashMap.newKeySet<Int>()
    private val isReleased = java.util.concurrent.atomic.AtomicBoolean(false)

    private var clackIds: IntArray = intArrayOf()
    private var woodClickIds: IntArray = intArrayOf()
    private var pebbleSlideIds: IntArray = intArrayOf()
    private var pickupId: Int = 0
    private var captureId: Int = 0
    private var previewTickId: Int = 0
    private var invalidThudId: Int = 0
    private var victoryId: Int = 0
    private var defeatId: Int = 0
    private var levelUpId: Int = 0
    private var puzzleWinId: Int = 0

    private val dropVariantIdx = AtomicInteger(0)
    private val clickVariantIdx = AtomicInteger(0)
    private val slideVariantIdx = AtomicInteger(0)
    private val jitterRng = Random(System.nanoTime())

    private val isRobolectric: Boolean
        get() = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    init {
        if (masterVolume <= 0f || masterVolume > 1f) {
            masterVolume = getSavedVolume(appContext)
        }
        if (!isRobolectric) {
            scope.launch {
                runCatching { initSoundPool() }
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "tsoro_ui_prefs"
        private const val KEY_EFFECTS_VOLUME = "effects_volume"

        @Volatile
        var masterVolume: Float = 0.85f

        fun getSavedVolume(context: Context): Float {
            return runCatching {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.getFloat(KEY_EFFECTS_VOLUME, 0.85f).coerceIn(0f, 1f)
            }.getOrDefault(0.85f).also { masterVolume = it }
        }

        fun setSavedVolume(context: Context, volume: Float) {
            val clamped = volume.coerceIn(0f, 1f)
            masterVolume = clamped
            runCatching {
                context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putFloat(KEY_EFFECTS_VOLUME, clamped)
                    .apply()
            }
        }
    }

    private fun initSoundPool() {
        if (isReleased.get()) return
        val pool = SoundPool.Builder()
            .setMaxStreams(10)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()

        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                loadedIds.add(sampleId)
            }
        }

        val cacheDir = File(appContext.cacheDir, "tsoro_sfx_v2").apply { mkdirs() }

        val clackFiles = listOf(
            writeWav(File(cacheDir, "clack_1.wav"), TsoroAudioSynth.synthesizeStoneClack(520.0, 1340.0, 62)),
            writeWav(File(cacheDir, "clack_2.wav"), TsoroAudioSynth.synthesizeStoneClack(585.0, 1480.0, 56)),
            writeWav(File(cacheDir, "clack_3.wav"), TsoroAudioSynth.synthesizeStoneClack(475.0, 1210.0, 66))
        )
        val woodClickFiles = listOf(
            writeWav(File(cacheDir, "wood_click_1.wav"), TsoroAudioSynth.synthesizeWoodClick(640.0, 1480.0, 38, 101)),
            writeWav(File(cacheDir, "wood_click_2.wav"), TsoroAudioSynth.synthesizeWoodClick(710.0, 1610.0, 34, 103)),
            writeWav(File(cacheDir, "wood_click_3.wav"), TsoroAudioSynth.synthesizeWoodClick(585.0, 1360.0, 42, 107))
        )
        val pebbleSlideFiles = listOf(
            writeWav(File(cacheDir, "pebble_slide_1.wav"), TsoroAudioSynth.synthesizePebbleSlide(185, 1620.0, 307)),
            writeWav(File(cacheDir, "pebble_slide_2.wav"), TsoroAudioSynth.synthesizePebbleSlide(210, 1440.0, 313))
        )
        val pickupFile = writeWav(File(cacheDir, "pickup.wav"), TsoroAudioSynth.synthesizePickupScoop())
        val captureFile = writeWav(File(cacheDir, "capture.wav"), TsoroAudioSynth.synthesizeCaptureChord())
        val previewFile = writeWav(File(cacheDir, "wood_detent.wav"), TsoroAudioSynth.synthesizeWoodDetent())
        val invalidFile = writeWav(File(cacheDir, "invalid_thud.wav"), TsoroAudioSynth.synthesizeInvalidWoodThud())
        val victoryFile = writeWav(File(cacheDir, "victory.wav"), TsoroAudioSynth.synthesizeVictoryStinger())
        val defeatFile = writeWav(File(cacheDir, "defeat.wav"), TsoroAudioSynth.synthesizeDefeatStinger())
        val levelUpFile = writeWav(File(cacheDir, "level_up.wav"), TsoroAudioSynth.synthesizeLevelUpChime())
        val puzzleWinFile = writeWav(File(cacheDir, "puzzle_win.wav"), TsoroAudioSynth.synthesizePuzzleWinChime())

        if (isReleased.get()) {
            pool.release()
            return
        }

        clackIds = clackFiles.map { pool.load(it.absolutePath, 1) }.toIntArray()
        woodClickIds = woodClickFiles.map { pool.load(it.absolutePath, 1) }.toIntArray()
        pebbleSlideIds = pebbleSlideFiles.map { pool.load(it.absolutePath, 1) }.toIntArray()
        pickupId = pool.load(pickupFile.absolutePath, 1)
        captureId = pool.load(captureFile.absolutePath, 1)
        previewTickId = pool.load(previewFile.absolutePath, 1)
        invalidThudId = pool.load(invalidFile.absolutePath, 1)
        victoryId = pool.load(victoryFile.absolutePath, 1)
        defeatId = pool.load(defeatFile.absolutePath, 1)
        levelUpId = pool.load(levelUpFile.absolutePath, 1)
        puzzleWinId = pool.load(puzzleWinFile.absolutePath, 1)

        soundPool = pool
    }

    fun playDrop(soundEnabled: Boolean, hapticsEnabled: Boolean, cascadeLevel: Int = 0) {
        if (soundEnabled && clackIds.isNotEmpty()) {
            val id = clackIds[dropVariantIdx.getAndIncrement() % clackIds.size]
            val jitter = (jitterRng.nextFloat() - 0.5f) * 0.045f
            val rate = (1.0f + (cascadeLevel.coerceAtMost(5) * 0.035f) + jitter).coerceIn(0.94f, 1.24f)
            playSound(id, volume = 0.86f, rate = rate)
        }
        if (hapticsEnabled) {
            vibrateTick(strength = (75 + cascadeLevel * 10).coerceAtMost(130))
        }
    }

    fun playPickup(soundEnabled: Boolean, hapticsEnabled: Boolean, isCascade: Boolean = false) {
        if (soundEnabled && pickupId != 0) {
            playSound(pickupId, volume = if (isCascade) 0.90f else 0.78f, rate = if (isCascade) 1.12f else 1.0f)
        }
        if (hapticsEnabled) {
            if (isCascade) {
                vibrateCascadePickup()
            } else {
                vibrateClick(amplitude = 105)
            }
        }
    }

    /**
     * Plays organic soapstone pebble sliding audio across a carved wooden trough.
     * Supports pitch/speed modulation for sowing arcs, Draft slides, and capture sweeps.
     */
    fun playPebbleSlide(
        soundEnabled: Boolean,
        hapticsEnabled: Boolean,
        rate: Float = 1.0f,
        volume: Float = 0.68f,
        withHaptic: Boolean = true
    ) {
        if (soundEnabled && pebbleSlideIds.isNotEmpty()) {
            val id = pebbleSlideIds[slideVariantIdx.getAndIncrement() % pebbleSlideIds.size]
            val jitter = (jitterRng.nextFloat() - 0.5f) * 0.06f
            playSound(id, volume = volume.coerceIn(0.1f, 1.0f), rate = (rate + jitter).coerceIn(0.75f, 1.45f))
        }
        if (hapticsEnabled && withHaptic) {
            vibrateTick(strength = 54)
        }
    }

    fun playCapture(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (soundEnabled && captureId != 0) {
            playSound(captureId, volume = 0.95f, rate = 1.0f)
        }
        if (hapticsEnabled) {
            vibrateCapture()
        }
    }

    fun playPreviewLock(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (soundEnabled && previewTickId != 0) {
            val jitter = (jitterRng.nextFloat() - 0.5f) * 0.04f
            playSound(previewTickId, volume = 0.52f, rate = (1.0f + jitter).coerceIn(0.92f, 1.12f))
        }
        if (hapticsEnabled) {
            vibrateTick(strength = 48)
        }
    }

    fun playInvalidMove(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (soundEnabled && invalidThudId != 0) {
            playSound(invalidThudId, volume = 0.66f, rate = 1.0f)
        }
        if (hapticsEnabled) {
            vibrateClick(amplitude = 88)
        }
    }

    /**
     * Tactile multi-variant carved hardwood click for neumorphic buttons, chips, and toggles.
     */
    fun playButtonTap(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        playWoodClick(soundEnabled = soundEnabled, hapticsEnabled = hapticsEnabled)
    }

    fun playWoodClick(
        soundEnabled: Boolean,
        hapticsEnabled: Boolean,
        volume: Float = 0.68f,
        rate: Float = 1.0f
    ) {
        if (soundEnabled && woodClickIds.isNotEmpty()) {
            val id = woodClickIds[clickVariantIdx.getAndIncrement() % woodClickIds.size]
            val jitter = (jitterRng.nextFloat() - 0.5f) * 0.05f
            playSound(id, volume = volume.coerceIn(0.1f, 1.0f), rate = (rate + jitter).coerceIn(0.88f, 1.16f))
        }
        if (hapticsEnabled) {
            vibrateClick(amplitude = 68)
        }
    }

    fun playMatchOutcome(won: Boolean, soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (soundEnabled) {
            val id = if (won) victoryId else defeatId
            if (id != 0) playSound(id, volume = 0.9f, rate = 1.0f)
        }
        if (hapticsEnabled) {
            if (won) vibrateVictory() else vibrateClick(amplitude = 120)
        }
    }

    fun playLevelUp(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (soundEnabled && levelUpId != 0) {
            playSound(levelUpId, volume = 0.92f, rate = 1.0f)
        }
        if (hapticsEnabled) {
            vibrateVictory()
        }
    }

    fun playPuzzleSolved(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (soundEnabled && puzzleWinId != 0) {
            playSound(puzzleWinId, volume = 0.92f, rate = 1.0f)
        }
        if (hapticsEnabled) {
            vibrateVictory()
        }
    }

    fun release() {
        if (isReleased.compareAndSet(false, true)) {
            scope.cancel()
            loadedIds.clear()
            runCatching { soundPool?.release() }
            soundPool = null
        }
    }

    private fun playSound(soundId: Int, volume: Float, rate: Float) {
        if (soundId == 0 || isReleased.get()) return
        val scaled = (volume * masterVolume).coerceIn(0f, 1f)
        if (scaled <= 0.01f) return
        val pool = soundPool ?: return
        if (loadedIds.isNotEmpty() && soundId !in loadedIds) return
        runCatching {
            pool.play(soundId, scaled, scaled, 1, 0, rate)
        }
    }

    private fun vibrateTick(strength: Int) {
        runCatching {
            val vibrator = getVibrator() ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(10L, strength.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(10L)
            }
        }
    }

    private fun vibrateClick(amplitude: Int) {
        runCatching {
            val vibrator = getVibrator() ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(16L, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(16L)
            }
        }
    }

    private fun vibrateCascadePickup() {
        runCatching {
            val vibrator = getVibrator() ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createWaveform(
                        longArrayOf(0L, 14L, 28L, 18L),
                        intArrayOf(0, 110, 0, 160),
                        -1
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(25L)
            }
        }
    }

    private fun vibrateCapture() {
        runCatching {
            val vibrator = getVibrator() ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createWaveform(
                        longArrayOf(0L, 24L, 36L, 42L),
                        intArrayOf(0, 165, 0, 235),
                        -1
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(55L)
            }
        }
    }

    private fun vibrateVictory() {
        runCatching {
            val vibrator = getVibrator() ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createWaveform(
                        longArrayOf(0L, 22L, 55L, 24L, 55L, 48L),
                        intArrayOf(0, 130, 0, 175, 0, 240),
                        -1
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(80L)
            }
        }
    }

    private fun getVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun writeWav(file: File, pcm: ShortArray): File {
        if (!file.exists() || file.length() < 44L) {
            file.writeBytes(TsoroAudioSynth.encodeWav(pcm))
        }
        return file
    }
}
