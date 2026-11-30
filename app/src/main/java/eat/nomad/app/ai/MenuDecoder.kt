package eat.nomad.app.ai

import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.InferenceSource
import eat.nomad.app.Graph

/**
 * Menu Decoder pipeline: raw OCR text -> structured, translated menu.
 * Optional structured model decoder. The scan pipeline uses LocalMenuDecoder
 * directly to keep scans offline-first.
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
        if (!Graph.hasValidatedInternet()) {
            return decodeOffline(prompt, maxOutputTokens)
        }
        var last: Throwable? = null
        for (modelName in HybridAi.CLOUD_MODELS) {
            for (budget in listOf(maxOutputTokens, HybridAi.CLOUD_RETRY_MAX_TOKENS).distinct()) {
                val attempt = runCatching {
                    HybridAi.cloudModel(modelName, budget)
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
            if (!CloudModelPolicy.isModelGone(last?.message) &&
                !CloudModelPolicy.isCapacityFailure(last?.message)
            ) throw last!!
        }
        throw last ?: error("No cloud model could answer")
    }

    private suspend fun decodeOffline(prompt: String, maxOutputTokens: Int): AiAnswer<DecodedMenu> {
        val response = HybridAi.offlineModel(maxOutputTokens.coerceAtMost(HybridAi.ON_DEVICE_MAX_TOKENS))
            .generateObject(DecodedMenu.firebaseAISchema(), prompt)
        val menu = response.getObject() ?: error("On-device model returned no structured menu")
        return AiAnswer(menu, sourceOf(response.response.inferenceSource))
    }

    private fun sourceOf(s: InferenceSource?) =
        if (HybridAi.isOnDevice(s)) AiSource.ON_DEVICE else AiSource.IN_CLOUD
}
