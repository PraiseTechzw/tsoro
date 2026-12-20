package com.example.feedback

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin 22.05kHz 16-bit mono PCM acoustic synthesizer for Tsoro.
 * Produces organic carved-wood clicks, soapstone pebble slides, hollow pit clacks,
 * and mbira/djembe chimes with zero external audio assets required.
 */
object TsoroAudioSynth {

    const val SAMPLE_RATE = 22050

    /**
     * Tactile carved hardwood click (mukwa-style) with a crisp knock transient,
     * slight downward pitch bend, and dual wood-body formants.
     */
    fun synthesizeWoodClick(
        pitchHz: Double = 640.0,
        bodyHz: Double = 1480.0,
        durationMs: Int = 38,
        seed: Int = 101
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val rng = Random(seed)
        val out = ShortArray(count)
        var lpState = 0.0
        var phaseMain = 0.0
        var phaseBody = 0.0
        var phaseRim = 0.0

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            // Crisp woody knock transient (short band-limited noise burst)
            val white = rng.nextDouble() * 2.0 - 1.0
            lpState += 0.34 * (white - lpState)
            val knock = (white - lpState * 0.45) * exp(-t * 480.0)

            // Subtle downward impact pitch drop sells the physical click weight
            val bend = 1.0 + 0.14 * exp(-t * 210.0)
            phaseMain += 2.0 * PI * (pitchHz * bend) / SAMPLE_RATE
            phaseBody += 2.0 * PI * (bodyHz * bend) / SAMPLE_RATE
            phaseRim += 2.0 * PI * (bodyHz * 1.62) / SAMPLE_RATE

            val main = sin(phaseMain) * exp(-t * 145.0)
            val body = sin(phaseBody) * exp(-t * 235.0)
            val rim = sin(phaseRim) * exp(-t * 360.0)

            val attack = (t / 0.0012).coerceIn(0.0, 1.0)
            val tailFade = ((durationMs / 1000.0 - t) / 0.004).coerceIn(0.0, 1.0)
            val sample = (0.48 * main + 0.28 * body + 0.12 * rim + 0.28 * knock) * attack * tailFade
            out[i] = clampToPcm16(sample * 0.78)
        }
        return out
    }

    /**
     * Delicate bright wooden detent tick for pit hover/preview locks and piece selection.
     */
    fun synthesizeWoodDetent(): ShortArray {
        val durationMs = 28
        val count = (SAMPLE_RATE * durationMs) / 1000
        val rng = Random(211)
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val transient = (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 580.0)
            val tone = sin(2.0 * PI * 980.0 * t) * exp(-t * 240.0)
            val overtone = sin(2.0 * PI * 1890.0 * t) * exp(-t * 340.0)
            val attack = (t / 0.0008).coerceIn(0.0, 1.0)
            val sample = (0.46 * tone + 0.22 * overtone + 0.22 * transient) * attack
            out[i] = clampToPcm16(sample * 0.56)
        }
        return out
    }

    /**
     * Soft muted double hollow knock signaling a blocked or invalid move.
     */
    fun synthesizeInvalidWoodThud(): ShortArray {
        val durationMs = 115
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val hit1 = sin(2.0 * PI * 225.0 * t) * exp(-t * 68.0) +
                0.30 * sin(2.0 * PI * 410.0 * t) * exp(-t * 95.0)
            val dt2 = t - 0.052
            val hit2 = if (dt2 > 0.0) {
                sin(2.0 * PI * 195.0 * dt2) * exp(-dt2 * 74.0) +
                    0.26 * sin(2.0 * PI * 365.0 * dt2) * exp(-dt2 * 105.0)
            } else 0.0
            val sample = 0.55 * hit1 + 0.45 * hit2
            out[i] = clampToPcm16(sample * 0.65)
        }
        return out
    }

    /**
     * Smooth soapstone pebble sliding across a carved wooden trough:
     * band-pass filtered grain friction + subtle cavity resonance + micro-chatter
     * ticks + soft settling stone tap at the end of the slide.
     */
    fun synthesizePebbleSlide(
        durationMs: Int = 185,
        centerFreqHz: Double = 1650.0,
        seed: Int = 307
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val totalSec = durationMs / 1000.0
        val rng = Random(seed)
        val out = ShortArray(count)

        // Pre-pick 5 subtle wood-grain chatter instants along the middle of the slide
        val chatterTimes = DoubleArray(5) { idx ->
            totalSec * (0.14 + idx * 0.14 + rng.nextDouble() * 0.06)
        }
        val chatterFreqs = DoubleArray(5) { 920.0 + rng.nextDouble() * 680.0 }

        // State-variable bandpass filter state for organic scraping grain
        var low = 0.0
        var band = 0.0
        var cavityPhase = 0.0

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = (t / totalSec).coerceIn(0.0, 1.0)

            // Smooth bell-shaped slide velocity envelope (gentle start, brisk middle, soft settle)
            val velocityEnv = sin(PI * u).let { it * it } * (0.65 + 0.35 * exp(-((u - 0.42) * (u - 0.42)) / 0.08))

            // Sweeping bandpass friction frequency follows stone speed across wood grain
            val freq = centerFreqHz * (0.76 + 0.44 * sin(PI * u))
            val f = (2.0 * sin(PI * freq / SAMPLE_RATE)).coerceIn(0.02, 0.72)
            val q = 0.36
            val noise = rng.nextDouble() * 2.0 - 1.0
            low += f * band
            val high = noise - low - q * band
            band += f * high

            // Subtle hollow wooden trough resonance underneath
            val cavityFreq = 250.0 + 135.0 * sin(PI * u)
            cavityPhase += 2.0 * PI * cavityFreq / SAMPLE_RATE
            val cavity = sin(cavityPhase) * velocityEnv * 0.16

            // Subtle stone-on-grain micro-chatter clicks
            var chatter = 0.0
            for (c in chatterTimes.indices) {
                val dt = t - chatterTimes[c]
                if (dt in 0.0..0.016) {
                    chatter += sin(2.0 * PI * chatterFreqs[c] * dt) * exp(-dt * 340.0) * 0.18
                }
            }

            // Gentle settling tap right as the pebble stops in the pit
            val settleDt = t - totalSec * 0.84
            val settle = if (settleDt in 0.0..0.032) {
                sin(2.0 * PI * 540.0 * settleDt) * exp(-settleDt * 185.0) * 0.30 +
                    sin(2.0 * PI * 1180.0 * settleDt) * exp(-settleDt * 290.0) * 0.14
            } else 0.0

            val tailFade = ((totalSec - t) / 0.012).coerceIn(0.0, 1.0)
            val sample = (band * 0.72 * velocityEnv + cavity + chatter + settle) * tailFade
            out[i] = clampToPcm16(sample * 0.78)
        }
        return out
    }

    /**
     * Soapstone pebble clacking into a carved wooden pit.
     */
    fun synthesizeStoneClack(
        woodFreq: Double,
        stoneFreq: Double,
        durationMs: Int
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val rng = Random(woodFreq.toInt())
        val out = ShortArray(count)
        var phaseWood = 0.0
        var phaseStone = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val bend = 1.0 + 0.10 * exp(-t * 190.0)
            phaseWood += 2.0 * PI * (woodFreq * bend) / SAMPLE_RATE
            phaseStone += 2.0 * PI * (stoneFreq * bend) / SAMPLE_RATE
            val woodEnv = exp(-t * 68.0)
            val stoneEnv = exp(-t * 165.0)
            val transientNoise = (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 440.0)
            val sample = 0.54 * sin(phaseWood) * woodEnv +
                0.33 * sin(phaseStone) * stoneEnv +
                0.20 * transientNoise
            out[i] = clampToPcm16(sample * 0.74)
        }
        return out
    }

    /**
     * Gathering pebbles out of a carved wooden pit (short sweep + double stone click).
     */
    fun synthesizePickupScoop(): ShortArray {
        val durationMs = 95
        val count = (SAMPLE_RATE * durationMs) / 1000
        val rng = Random(409)
        val out = ShortArray(count)
        var lp = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val white = rng.nextDouble() * 2.0 - 1.0
            lp += 0.22 * (white - lp)
            val brush = (white - lp) * sin(PI * (t / 0.095).coerceIn(0.0, 1.0)) * 0.18
            val p1 = sin(2.0 * PI * 365.0 * t) * exp(-t * 95.0)
            val p2 = if (t > 0.026) sin(2.0 * PI * 505.0 * (t - 0.026)) * exp(-(t - 0.026) * 90.0) else 0.0
            val p3 = if (t > 0.048) sin(2.0 * PI * 610.0 * (t - 0.048)) * exp(-(t - 0.048) * 110.0) else 0.0
            val sample = 0.44 * p1 + 0.40 * p2 + 0.22 * p3 + brush
            out[i] = clampToPcm16(sample * 0.68)
        }
        return out
    }

    fun synthesizeCaptureChord(): ShortArray {
        val count = (SAMPLE_RATE * 270) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val thud1 = sin(2.0 * PI * 185.0 * t) * exp(-t * 28.0)
            val thud2 = if (t > 0.068) sin(2.0 * PI * 142.0 * (t - 0.068)) * exp(-(t - 0.068) * 26.0) else 0.0
            val note1 = sin(2.0 * PI * 523.25 * t) * exp(-t * 17.0)
            val note2 = if (t > 0.055) sin(2.0 * PI * 783.99 * (t - 0.055)) * exp(-(t - 0.055) * 15.0) else 0.0
            val shimmer = if (t > 0.09) sin(2.0 * PI * 1046.5 * (t - 0.09)) * exp(-(t - 0.09) * 22.0) else 0.0
            val sample = 0.28 * thud1 + 0.20 * thud2 + 0.30 * note1 + 0.34 * note2 + 0.14 * shimmer
            out[i] = clampToPcm16(sample * 0.72)
        }
        return out
    }

    fun synthesizeVictoryStinger(): ShortArray {
        val count = (SAMPLE_RATE * 460) / 1000
        val out = ShortArray(count)
        val freqs = doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
        val starts = doubleArrayOf(0.0, 0.08, 0.16, 0.24)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            var mix = 0.0
            for (n in freqs.indices) {
                val dt = t - starts[n]
                if (dt >= 0.0) {
                    mix += sin(2.0 * PI * freqs[n] * dt) * exp(-dt * 10.5) * 0.34
                }
            }
            out[i] = clampToPcm16(mix)
        }
        return out
    }

    fun synthesizeDefeatStinger(): ShortArray {
        val count = (SAMPLE_RATE * 380) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val n1 = sin(2.0 * PI * 392.0 * t) * exp(-t * 14.0) * 0.42
            val n2 = if (t > 0.13) sin(2.0 * PI * 293.66 * (t - 0.13)) * exp(-(t - 0.13) * 11.0) * 0.45 else 0.0
            out[i] = clampToPcm16(n1 + n2)
        }
        return out
    }

    fun synthesizeLevelUpChime(): ShortArray {
        val count = (SAMPLE_RATE * 620) / 1000
        val out = ShortArray(count)
        val freqs = doubleArrayOf(523.25, 659.25, 783.99, 987.77, 1318.51)
        val starts = doubleArrayOf(0.0, 0.075, 0.15, 0.225, 0.30)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            var mix = 0.0
            for (n in freqs.indices) {
                val dt = t - starts[n]
                if (dt >= 0.0) {
                    val fundamental = sin(2.0 * PI * freqs[n] * dt) * exp(-dt * 9.0)
                    val overtone = sin(2.0 * PI * (freqs[n] * 2.0) * dt) * exp(-dt * 24.0) * 0.22
                    mix += (fundamental + overtone) * 0.28
                }
            }
            out[i] = clampToPcm16(mix)
        }
        return out
    }

    fun synthesizePuzzleWinChime(): ShortArray {
        val count = (SAMPLE_RATE * 480) / 1000
        val out = ShortArray(count)
        val freqs = doubleArrayOf(587.33, 739.99, 880.0, 1174.66)
        val starts = doubleArrayOf(0.0, 0.065, 0.13, 0.195)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            var mix = 0.0
            for (n in freqs.indices) {
                val dt = t - starts[n]
                if (dt >= 0.0) {
                    mix += (sin(2.0 * PI * freqs[n] * dt) * exp(-dt * 11.0) +
                        sin(2.0 * PI * freqs[n] * 3.0 * dt) * exp(-dt * 35.0) * 0.15) * 0.30
                }
            }
            out[i] = clampToPcm16(mix)
        }
        return out
    }

    fun encodeWav(pcm: ShortArray, sampleRate: Int = SAMPLE_RATE): ByteArray {
        val dataSize = pcm.size * 2
        val total = ByteArray(44 + dataSize)
        val buffer = ByteBuffer.wrap(total).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
        buffer.putInt(36 + dataSize)
        buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
        buffer.put("fmt ".toByteArray(Charsets.US_ASCII))
        buffer.putInt(16)
        buffer.putShort(1)
        buffer.putShort(1)
        buffer.putInt(sampleRate)
        buffer.putInt(sampleRate * 2)
        buffer.putShort(2)
        buffer.putShort(16)
        buffer.put("data".toByteArray(Charsets.US_ASCII))
        buffer.putInt(dataSize)
        for (s in pcm) buffer.putShort(s)
        return total
    }

    private fun clampToPcm16(sample: Double): Short {
        val clamped = when {
            sample.isNaN() -> 0.0
            abs(sample) > 0.98 -> if (sample > 0) 0.98 else -0.98
            else -> sample
        }
        return (clamped * Short.MAX_VALUE).toInt()
            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
}
