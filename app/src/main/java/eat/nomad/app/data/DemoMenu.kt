package eat.nomad.app.data

import eat.nomad.app.ai.DecodedDish

/**
 * Demo menus — ported from the frontend's data.ts DEMO_DISHES. These let the
 * whole order flow (tick → compose → speak → listen) be demoed and tested
 * without a camera or network, and they exercise the offline template path.
 */

data class DemoDish(
    val id: String,
    val page: Int,
    val localName: String,
    val romanized: String,
    val englishName: String,
    val priceText: String,
    val isHeading: Boolean = false
)

/** Real Tokyo teishoku-ya menu, two pages. */
val DEMO_DISHES: List<DemoDish> = listOf(
    DemoDish("oyako", 0, "親子丼", "oyakodon", "Oyako Chicken Bowl", "¥498"),
    DemoDish("salad", 0, "サラダセット", "sarada setto", "Salad Set", "+¥188"),
    DemoDish("potato", 0, "ポテトサラダセット", "poteto sarada setto", "Potato Salad Set", "+¥218"),
    DemoDish("pickles", 0, "お新香セット", "oshinko setto", "Pickles Set", "+¥178"),
    DemoDish("kimchiset", 0, "キムチセット", "kimuchi setto", "Kimchi Set", "+¥178"),
    DemoDish("karaset", 0, "唐揚げセット", "karaage setto", "Fried Chicken Set", "+¥188"),
    DemoDish("tonjiru", 0, "豚汁", "tonjiru", "Pork Miso Soup", "+¥120"),
    DemoDish("asari", 0, "あさり汁", "asari-jiru", "Asari Clam Soup", "+¥100"),
    DemoDish("karateishoku", 0, "から揚げ定食", "karaage teishoku", "Fried Chicken Meal", "¥608"),
    DemoDish("h-meal", 0, "から揚げ定食・丼", "karaage teishoku・don", "Fried Chicken Meal & Bowl", "", isHeading = true),
    DemoDish("negishio", 1, "ねぎ塩から揚げ定食", "negishio karaage teishoku", "Fried Chicken & Salty Green Onion Meal", "¥708"),
    DemoDish("yurinchi", 1, "油淋鶏定食", "yūrinchī teishoku", "Chinese-style Fried Chicken Meal", "¥708"),
    DemoDish("tartar", 1, "タルタルから揚げ定食", "tarutaru karaage teishoku", "Fried Chicken Meal with Tartar Sauce", "¥708"),
    DemoDish("karadon", 1, "から揚げ丼", "karaage-don", "Fried Chicken Bowl", "¥478"),
    DemoDish("negidon", 1, "ねぎ塩から揚げ丼", "negishio karaage-don", "Fried Chicken & Salty Green Onion Bowl", "¥578"),
    DemoDish("gyudon", 1, "から揚げ牛丼", "karaage gyūdon", "Fried Chicken & Beef Bowl", "¥578"),
    DemoDish("yurindon", 1, "油淋鶏丼", "yūrinchī-don", "Chinese-style Fried Chicken Bowl", "¥578"),
    DemoDish("tartardon", 1, "タルタルから揚げ丼", "tarutaru karaage-don", "Fried Chicken Bowl with Tartar Sauce", "¥578"),
    DemoDish("h-side", 1, "サイドメニュー", "saido menyū", "Side orders", "", isHeading = true),
    DemoDish("egg", 1, "生玉子", "nama tamago", "Raw Egg", "¥88"),
    DemoDish("cheese", 1, "チーズ", "chīzu", "Cheese", "¥128"),
    DemoDish("kimchi", 1, "キムチ", "kimuchi", "Kimchi", "¥128"),
    DemoDish("miso", 1, "味噌汁", "misoshiru", "Miso Soup", "¥78")
)

/** Maps a demo dish into the same shape the AI decoder produces. */
fun DemoDish.toDecodedDish(): DecodedDish = DecodedDish(
    localName = localName,
    englishName = englishName,
    romanized = romanized,
    description = "",
    ingredients = emptyList(),
    allergens = emptyList(),
    spiceLevel = "mild",
    dietaryTags = emptyList(),
    priceText = priceText,
    priceValue = Regex("\\d+(?:\\.\\d+)?").find(priceText)?.value?.toDoubleOrNull() ?: 0.0,
    variants = emptyList(),
    confidence = 1.0
)

/** The sample menu as a pre-"decoded" menu: language ja, 2 pages of dishes. */
fun demoMenu(): eat.nomad.app.ai.DecodedMenu = eat.nomad.app.ai.DecodedMenu(
    menuLanguage = "ja",
    restaurantContext = "Sample Tokyo teishoku restaurant (demo menu)",
    dishes = DEMO_DISHES.filterNot { it.isHeading }.map { it.toDecodedDish() }
)
