package eat.nomad.app.ai

import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.InferenceSource

/**
 * Voice Order Mode, step 1: the user ticks dishes, presses "Order",
 * and this composes the polite spoken order in the restaurant's language.
 * The UI shows spokenLocal on screen while TTS reads it aloud.
 */
@OptIn(PublicPreviewAPI::class)
class OrderComposer {

    /** One selected dish line, e.g. "Ramen x1 (¥900)". Built by the UI. */
    data class SelectedDish(
        val localName: String,
        val englishName: String,
        val quantity: Int,
        val priceText: String = "",
        /** Chosen DishVariant label (local or english), if the dish is multi-price. */
        val variant: String? = null
    )

    suspend fun compose(
        dishes: List<SelectedDish>,
        localLanguage: String
    ): AiAnswer<PoliteOrder> {
        require(dishes.isNotEmpty()) { "No dishes selected" }
        val dishList = dishes.joinToString("\n") { d ->
            buildString {
                val name = if (d.variant.isNullOrBlank()) d.localName else "${d.localName} — ${d.variant}"
                append("- $name (${d.englishName}) x${d.quantity}")
                if (d.priceText.isNotBlank()) append(" — ${d.priceText}")
            }
        }
        val response = HybridAi.model()
            .generateObject(PoliteOrder.firebaseAISchema(), Prompts.composeOrder(dishList, localLanguage))
        val order = response.getObject()
            ?: error("Model returned no structured order")
        return AiAnswer(order, sourceOf(response.response.inferenceSource))
    }

    private fun sourceOf(s: InferenceSource?) =
        if (HybridAi.isOnDevice(s)) AiSource.ON_DEVICE else AiSource.IN_CLOUD
}
