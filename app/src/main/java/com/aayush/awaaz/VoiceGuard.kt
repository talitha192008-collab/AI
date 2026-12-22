package com.aayush.awaaz

import kotlin.math.abs

// Bahut basic voice-match: recording ke waqt awaaz ki "pitch range" save
// hoti hai, aur baad me usi range se compare hota hai. Ye asli AI
// speaker-verification jitna sahi nahi hai (wo bada alag model maangta
// hai) — par bilkul alag awaaz ko rok dega.
object VoiceGuard {
    fun fingerprint(avgPitchHz: Int): String = "p$avgPitchHz"
    fun matches(saved: String?, nowPitchHz: Int): Boolean {
        if (saved == null) return true
        val savedHz = saved.removePrefix("p").toIntOrNull() ?: return true
        return abs(savedHz - nowPitchHz) < 40
    }
}
