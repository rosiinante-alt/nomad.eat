package dev.nomayd.app.ai

import kotlinx.serialization.Serializable
import com.google.firebase.ai.annotations.Generable
import com.google.firebase.ai.annotations.Guide

/**
 * Structured output for the Voice Order Mode: what the phone says out loud,
 * plus what the waiter is likely to say back.
 */
@Serializable
@Generable(description = "A polite restaurant order composed in the restaurant's local language")
data class PoliteOrder(
    @Guide(description = "The full polite order to speak aloud, written in the restaurant's local language and script")
    val spokenLocal: String,
    @Guide(description = "Romanized (latin-letter) pronunciation of spokenLocal")
    val spokenRomanized: String,
    @Guide(description = "Literal English back-translation of spokenLocal so the user can verify meaning")
    val spokenEnglish: String,
    @Guide(description = "Short version naming only the dishes and counts, in the local language, for pointing at a menu")
    val shortLocal: String,
    @Guide(description = "Romanized pronunciation of shortLocal")
    val shortRomanized: String,
    @Guide(description = "English back-translation of shortLocal")
    val shortEnglish: String,
    @Guide(description = "Two to four replies the waiter is most likely to say next, in the local language", minItems = 1, maxItems = 4)
    val likelyReplies: List<LikelyReply>
) {
    companion object
}

@Serializable
@Generable(description = "A reply the waiter might give after hearing the order")
data class LikelyReply(
    @Guide(description = "The reply in the local language and script")
    val local: String,
    @Guide(description = "Romanized pronunciation")
    val romanized: String,
    @Guide(description = "English translation")
    val english: String
) {
    companion object
}
