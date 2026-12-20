package com.example.feedback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TsoroAudioSynthTest {

    private fun assertValidPcm(name: String, pcm: ShortArray, minSamples: Int = 400) {
        assertTrue("$name should have at least $minSamples samples (got ${pcm.size})", pcm.size >= minSamples)
        var peak = 0
        var sumAbs = 0.0
        for (sample in pcm) {
            val a = abs(sample.toInt())
            if (a > peak) peak = a
            sumAbs += a
        }
        assertTrue("$name should be clearly audible (peak=$peak)", peak > 2500)
        assertTrue("$name should not hard-clip to full rail (peak=$peak)", peak < Short.MAX_VALUE)
        assertTrue("$name average energy should be non-zero", sumAbs / pcm.size > 50.0)
    }

    @Test
    fun `wood click variants synthesize crisp non-clipping acoustics`() {
        val c1 = TsoroAudioSynth.synthesizeWoodClick(640.0, 1480.0, 38, 101)
        val c2 = TsoroAudioSynth.synthesizeWoodClick(710.0, 1610.0, 34, 103)
        val c3 = TsoroAudioSynth.synthesizeWoodClick(585.0, 1360.0, 42, 107)
        assertValidPcm("wood_click_1", c1)
        assertValidPcm("wood_click_2", c2)
        assertValidPcm("wood_click_3", c3)
        assertTrue("variants should have distinct lengths", c1.size != c2.size && c2.size != c3.size)
    }

    @Test
    fun `pebble slide variants produce sustained sliding envelope`() {
        val s1 = TsoroAudioSynth.synthesizePebbleSlide(185, 1620.0, 307)
        val s2 = TsoroAudioSynth.synthesizePebbleSlide(210, 1440.0, 313)
        assertValidPcm("pebble_slide_1", s1, minSamples = 3500)
        assertValidPcm("pebble_slide_2", s2, minSamples = 3500)

        // Verify mid-slide has stronger energy than very start (smooth ease-in envelope)
        val startAvg = s1.take(200).map { abs(it.toInt()) }.average()
        val midAvg = s1.slice(s1.size / 3 until (s1.size * 2) / 3).map { abs(it.toInt()) }.average()
        assertTrue("mid-slide energy ($midAvg) should exceed initial start ($startAvg)", midAvg > startAvg * 2.0)
    }

    @Test
    fun `all remaining sound effects synthesize valid pcm and wav headers`() {
        val detent = TsoroAudioSynth.synthesizeWoodDetent()
        val invalid = TsoroAudioSynth.synthesizeInvalidWoodThud()
        val clack = TsoroAudioSynth.synthesizeStoneClack(520.0, 1340.0, 62)
        val pickup = TsoroAudioSynth.synthesizePickupScoop()
        val capture = TsoroAudioSynth.synthesizeCaptureChord()
        val victory = TsoroAudioSynth.synthesizeVictoryStinger()
        val defeat = TsoroAudioSynth.synthesizeDefeatStinger()
        val levelUp = TsoroAudioSynth.synthesizeLevelUpChime()
        val puzzleWin = TsoroAudioSynth.synthesizePuzzleWinChime()

        assertValidPcm("wood_detent", detent)
        assertValidPcm("invalid_thud", invalid)
        assertValidPcm("stone_clack", clack)
        assertValidPcm("pickup_scoop", pickup)
        assertValidPcm("capture_chord", capture)
        assertValidPcm("victory", victory)
        assertValidPcm("defeat", defeat)
        assertValidPcm("level_up", levelUp)
        assertValidPcm("puzzle_win", puzzleWin)

        val wav = TsoroAudioSynth.encodeWav(detent)
        assertEquals(44 + detent.size * 2, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))
    }
}
