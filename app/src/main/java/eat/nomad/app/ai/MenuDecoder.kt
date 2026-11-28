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
    suspend fun decode(ocrText: String, hintLanguage: String, maxOutputTokens: Int = 3072): AiAnswer<DecodedMenu> {
        require(ocrText.isNotBlank()) { "OCR text is empty — nothing to decode" }
        val response = HybridAi.model(maxOutputTokens)
            .generateObject(DecodedMenu.firebaseAISchema(), Prompts.decodeMenu(ocrText, hintLanguage))
        val menu = response.getObject()
            ?: error("Model returned no structured menu")
        return AiAnswer(menu, sourceOf(response.response.inferenceSource))
    }

    private fun sourceOf(s: InferenceSource?) =
        if (HybridAi.isOnDevice(s)) AiSource.ON_DEVICE else AiSource.IN_CLOUD
}
