package eat.nomad.app.ai

/**
 * Prompt templates. Kept as pure functions so they are unit-testable and easy
 * to iterate without touching pipeline code.
 *
 * Constraints honored for on-device inference:
 *  - single-turn prompts (no chat history),
 *  - lean input (< ~3000 words), short-ish output,
 *  - no function calling / tools.
 */
object Prompts {

    fun decodeMenu(ocrText: String, hintLanguage: String): String = buildString {
        appendLine("You are a menu decoder for travelers. Below is raw OCR text from a photo of a restaurant menu,")
        appendLine("most likely written in $hintLanguage.")
        appendLine()
        appendLine("Rules:")
        appendLine("- Extract every real dish. Ignore addresses, hours, phone numbers, headers and footers.")
        appendLine("- restaurantName: the name of the place exactly as printed at the top of the menu (fix obvious OCR noise in it, e.g. 'La-Bedaga de TPepe' is 'La Bodega de Pepe'). Empty when the menu shows no name.")
        appendLine("- restaurantContext: one short sentence about the kind of place and food it is.")
        appendLine("- localName: keep the original script and wording EXACTLY as printed.")
        appendLine("- englishName: translate; if no official translation exists, describe the dish faithfully.")
        appendLine("- romanized: latin-letter pronunciation guide. Leave it empty when the name is already in Latin letters.")
        appendLine("- Fill ingredients (at most 3), allergens, spiceLevel (mild|medium|hot|very_hot) and dietaryTags from culinary knowledge. Keep the description to one short phrase.")
        appendLine("- priceText: exactly as printed; priceValue: numeric, 0 if unknown.")
        appendLine("- If one dish has several orderable options with different prices (Egg/Chicken/Seafood, S/M/L, per portion), fill variants (localLabel exactly as printed, englishLabel, romanized, priceText, priceValue). Empty list otherwise.")
        appendLine("- sections: every printed section/heading title in menu order (localName exactly as printed, englishName, romanized). These are titles like 'Starters', 'Bebidas', 'サイドメニュー' — never dishes with prices. Empty list if the menu shows none.")
        appendLine("- confidence: how sure you are this line is a dish and your reading is right (0.0-1.0). Drop garbage lines.")
        appendLine()
        appendLine("OCR TEXT:")
        appendLine(ocrText.trim())
    }

    fun composeOrder(dishList: String, localLanguage: String): String = buildString {
        appendLine("You are helping a traveler who cannot speak $localLanguage order food at a restaurant.")
        appendLine("The traveler selected these dishes (name, quantity, price if known):")
        appendLine(dishList.trim())
        appendLine()
        appendLine("Compose what the traveler's phone should say out loud to the waiter in natural, polite $localLanguage:")
        appendLine("- spokenLocal: a natural polite order a local would say (greeting + dishes with counts + thank you).")
        appendLine("- shortLocal: an ultra-short version naming only the dishes and counts, for pointing at the menu quickly.")
        appendLine("- spokenRomanized / shortRomanized: latin-letter pronunciation.")
        appendLine("- spokenEnglish / shortEnglish: literal English back-translations so the traveler can verify meaning.")
        appendLine("- likelyReplies: 2-4 things the waiter would plausibly say next in $localLanguage (confirmation, clarifying question about size, spice, drinks), each with romanized + english.")
        appendLine("Use the local script for local fields (e.g. kana/kanji for Japanese, hangul for Korean).")
    }

    fun interpretHeard(heardText: String, localLanguage: String, orderedDishes: String): String = buildString {
        appendLine("A traveler is at a restaurant in a $localLanguage-speaking country. Their phone just spoke this order:")
        appendLine(orderedDishes.trim())
        appendLine()
        appendLine("The waiter replied. Speech-to-text heard:")
        appendLine(heardText.trim())
        appendLine()
        appendLine("Interpret the reply:")
        appendLine("- heardLocal: the cleaned-up transcript in the local language.")
        appendLine("- romanized + englishTranslation.")
        appendLine("- needsFromUser: one of none, confirmation, choice, other.")
        appendLine("- If the waiter asked something the traveler must answer, give ONE polite suggested response in the local language (suggestedResponseLocal + romanized + english). Otherwise leave it empty.")
    }
}
