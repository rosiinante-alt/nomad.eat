package eat.nomad.app.ai

import kotlinx.serialization.Serializable
import com.google.firebase.ai.annotations.Generable
import com.google.firebase.ai.annotations.Guide
import com.google.firebase.ai.type.PublicPreviewAPI

/**
 * Voice Order Mode, step 2 (conversation loop): the waiter answered —
 * interpret what speech-to-text heard and suggest the next thing to say.
 */
@Serializable
@Generable(description = "Interpretation of what the waiter said")
data class HeardReply(
    @Guide(description = "Cleaned-up transcript of the waiter's words in the local language")
    val heardLocal: String,
    @Guide(description = "Romanized pronunciation of the transcript")
    val romanized: String,
    @Guide(description = "English translation of what the waiter said")
    val englishTranslation: String,
    @Guide(description = "What the traveler needs to do: one of none, confirmation, choice, other")
    val needsFromUser: String,
    @Guide(description = "One polite suggested response in the local language, empty if not needed")
    val suggestedResponseLocal: String,
    @Guide(description = "Romanized pronunciation of the suggested response")
    val suggestedResponseRomanized: String,
    @Guide(description = "English translation of the suggested response")
    val suggestedResponseEnglish: String
) {
    companion object
}

@OptIn(PublicPreviewAPI::class)
class ReplyInterpreter {

    suspend fun interpret(
        heardText: String,
        localLanguage: String,
        orderedDishes: String
    ): AiAnswer<HeardReply> {
        val response = HybridAi.model(maxOutputTokens = 512)
            .generateObject(
                HeardReply.firebaseAISchema(),
                Prompts.interpretHeard(heardText, localLanguage, orderedDishes)
            )
        val reply = response.getObject()
            ?: error("Model returned no interpretation")
        return AiAnswer(
            reply,
            if (HybridAi.isOnDevice(response.response.inferenceSource)) AiSource.ON_DEVICE else AiSource.IN_CLOUD
        )
    }
}
