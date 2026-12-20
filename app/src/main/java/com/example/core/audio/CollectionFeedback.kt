package com.example.core.audio

import com.example.feedback.TsoroFeedback

/**
 * Semantic game-event feedback adapter reusing the existing low-latency
 * SoundPool + HD Haptics engine (TsoroFeedback) across all four games.
 */
class CollectionFeedback(private val base: TsoroFeedback) {
    fun playPiecePlace(sound: Boolean, haptics: Boolean) = base.playDrop(sound, haptics, cascadeLevel = 0)
    fun playPieceSlide(sound: Boolean, haptics: Boolean) =
        base.playPebbleSlide(sound, haptics, rate = 1.04f, volume = 0.72f, withHaptic = true)
    fun playCapture(sound: Boolean, haptics: Boolean) = base.playCapture(sound, haptics)
    fun playMillFormed(sound: Boolean, haptics: Boolean) = base.playCapture(sound, haptics)
    fun playKingPromotion(sound: Boolean, haptics: Boolean) = base.playMatchOutcome(true, sound, haptics)
    fun playInvalidMove(sound: Boolean, haptics: Boolean) = base.playInvalidMove(sound, haptics)
    fun playButtonTap(sound: Boolean, haptics: Boolean) = base.playButtonTap(sound, haptics)
    fun playOutcome(won: Boolean, sound: Boolean, haptics: Boolean) = base.playMatchOutcome(won, sound, haptics)
    fun playSelection(sound: Boolean, haptics: Boolean) = base.playPreviewLock(sound, haptics)
}
