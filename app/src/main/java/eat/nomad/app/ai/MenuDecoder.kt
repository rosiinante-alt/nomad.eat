package eat.nomad.app.ai

import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.InferenceSource

/**
 * Menu Decoder pipeline: raw OCR text -> structured, translated menu.
 * Runs on-device when possible (offline), cloud fallback otherwise.
 */
@OptIn(PublicPreviewAPI::class)
class MenuDecoder {

    /**
     * @param ocrText raw text from ML Kit OCR (see ocr/MenuTextRecognizer)
     * @param hintLanguage BCP-47 hint for the menu's language, e.g. "ja", "ko", "zh", "it"
     */
    suspend fun decode(
        ocrText: String,
        hintLanguage: String,
        maxOutputTokens: Int = HybridAi.CLOUD_MAX_TOKENS,
    ): AiAnswer<DecodedMenu> {
        require(ocrText.isNotBlank()) { "OCR text is empty — nothing to decode" }
        val prompt = Prompts.decodeMenu(ocrText, hintLanguage)
        var last: Throwable? = null
        for (modelName in HybridAi.CLOUD_MODELS) {
            for (budget in listOf(maxOutputTokens, HybridAi.CLOUD_RETRY_MAX_TOKENS).distinct()) {
                val attempt = runCatching {
                    HybridAi.model(modelName, budget)
                        .generateObject(DecodedMenu.firebaseAISchema(), prompt)
                }
                val response = attempt.getOrNull()
                if (response != null) {
                    val menu = response.getObject() ?: error("Model returned no structured menu")
                    return AiAnswer(menu, sourceOf(response.response.inferenceSource))
                }
                last = attempt.exceptionOrNull()
                // The answer was longer than the window: the same question
                // with more room answers, so the room is widened once.
                if (CloudModelPolicy.ranOutOfRoom(last?.message) &&
                    budget < HybridAi.CLOUD_RETRY_MAX_TOKENS
                ) {
                    continue
                }
                break
            }
            // Only a model that is gone is worth another name. Every other
            // failure (no connection, refused, out of quota) is the same for
            // every model, and the caller has to hear about it.
            if (!CloudModelPolicy.isModelGone(last?.message)) throw last!!
        }
        throw last ?: error("No cloud model could answer")
    }

    private fun sourceOf(s: InferenceSource?) =
        if (HybridAi.isOnDevice(s)) AiSource.ON_DEVICE else AiSource.IN_CLOUD
}
