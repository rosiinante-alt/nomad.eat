package eat.nomad.app.ai

import kotlinx.serialization.Serializable
import com.google.firebase.ai.annotations.Generable
import com.google.firebase.ai.annotations.Guide

/**
 * Structured-output schemas for the Menu Decoder, annotated for the Firebase AI
 * KSP processor. These work for BOTH on-device (Gemini Nano) and cloud
 * inference — the SDK translates them into constraints per backend.
 *
 * Rule: every @Generable data class needs an empty `companion object` so KSP
 * can generate the `firebaseAISchema()` extension.
 */

@Serializable
@Generable(description = "A restaurant menu decoded into traveler-friendly dishes")
data class DecodedMenu(
    @Guide(description = "BCP-47 code of the language the menu is written in, e.g. 'ja'")
    val menuLanguage: String,
    @Guide(description = "The name of the place exactly as printed at the top of the menu, empty if the menu shows no name")
    val restaurantName: String = "",
    @Guide(description = "One short sentence describing the restaurant or menu type, empty if unknown")
    val restaurantContext: String,
    @Guide(description = "Every dish found on the menu, in menu order", minItems = 1)
    val dishes: List<DecodedDish>,
    @Guide(description = "Printed section titles in menu order (e.g. 'Starters', '定食', 'Bebidas'), empty list if none found")
    val sections: List<DecodedSection> = emptyList()
) {
    companion object
}

@Serializable
@Generable(description = "One dish on the menu, translated and explained for a traveler")
data class DecodedDish(
    @Guide(description = "Dish name exactly as printed on the menu, verbatim")
    val localName: String,
    @Guide(description = "English name: translation if it exists, otherwise a faithful description like 'Grilled pork skewers'")
    val englishName: String,
    @Guide(description = "Romanized pronunciation of the local name for the traveler's language, empty when the name is already in Latin letters")
    val romanized: String,
    @Guide(description = "One short phrase (at most 8 words) in English describing what this dish is")
    val description: String,
    @Guide(description = "Main ingredients in English, at most 3, most important first")
    val ingredients: List<String>,
    @Guide(description = "Allergens present in this dish, empty list if none")
    val allergens: List<String>,
    @Guide(description = "Spice level: one of mild, medium, hot, very_hot")
    val spiceLevel: String,
    @Guide(description = "Dietary tags from: vegetarian, vegan, gluten_free, dairy_free, contains_meat, contains_seafood, raw")
    val dietaryTags: List<String>,
    @Guide(description = "Price exactly as printed on the menu, empty string if not shown")
    val priceText: String,
    @Guide(description = "Numeric price in the menu currency, 0 if unknown")
    val priceValue: Double,
    @Guide(description = "Orderable choices under this dish when the menu lists sizes, proteins or portions with different prices (e.g. Egg/Chicken/Seafood fried rice). Empty list for single-price items.")
    val variants: List<DishVariant>,
    @Guide(description = "Confidence from 0.0 to 1.0 that this is a real dish read from the OCR text")
    val confidence: Double
) {
    companion object
}

@Serializable
@Generable(description = "One purchasable option under a multi-price menu item")
data class DishVariant(
    @Guide(description = "Variant label exactly as printed, e.g. '鶏肉' or '大盛り'. Empty if only in English")
    val localLabel: String,
    @Guide(description = "English label for this option, e.g. 'Chicken', 'Large'")
    val englishLabel: String,
    @Guide(description = "Romanized pronunciation of the local label for the traveler, empty if only in English")
    val romanized: String,
    @Guide(description = "Price for this option exactly as printed, empty if not shown")
    val priceText: String,
    @Guide(description = "Numeric price of this option, 0 if unknown")
    val priceValue: Double
) {
    companion object
}

@Serializable
@Generable(description = "A printed section title on the menu, e.g. 'Starters' or '定食・丼'")
data class DecodedSection(
    @Guide(description = "Section title exactly as printed on the menu, verbatim")
    val localName: String,
    @Guide(description = "English translation of the section title")
    val englishName: String,
    @Guide(description = "Romanized pronunciation of the local title")
    val romanized: String
) {
    companion object
}
