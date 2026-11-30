package eat.nomad.app

import eat.nomad.app.translate.DishNameTranslator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The dish vocabulary is the difference between "Fried flowers" and
 * "Deep-fried peanuts": these are names read from real menus, plus the
 * camera's near-misses of them.
 */
class DishNameTranslatorTest {

    @Test
    fun readsIdiomaticEnglishForKnownDishes() {
        assertEquals("Mapo tofu", DishNameTranslator.translate("麻婆豆腐"))
        assertEquals("Kung pao chicken", DishNameTranslator.translate("宫保鸡丁"))
        assertEquals("Sweet and sour pork ribs", DishNameTranslator.translate("糖醋排骨"))
        assertEquals("Sichuan boiled beef", DishNameTranslator.translate("水煮牛肉"))
        assertEquals("Mapo tofu", DishNameTranslator.translate("麻婆豆腐"))
        assertEquals("Cold tossed radish skin", DishNameTranslator.translate("拌萝卜皮"))
    }

    @Test
    fun assemblesADishFromItsWords() {
        // No whole-dish entry: the vocabulary has to compose these.
        assertEquals("Boiled pork", DishNameTranslator.translate("永煮肉"))
        assertEquals("Liver tips", DishNameTranslator.translate("香肝尖"))
        // 脂 is the camera's 卤: the vocabulary reads the dish it nearly is.
        assertEquals("Braised pork intestine", DishNameTranslator.translate("脂肥肠"))
        assertEquals("Spring chicken", DishNameTranslator.translate("東童子鸡"))
        // 蕨跟粉 is the camera's 蕨根粉 (fern-root noodles).
        assertEquals("Fern-root noodles", DishNameTranslator.translate("東蕨跟粉"))
        assertEquals("Stir-fried shredded potato with green chili", DishNameTranslator.translate("尖椒土豆丝"))
        assertEquals(
            "Shredded bamboo shoots with scallion oil",
            DishNameTranslator.translate("葱油笋丝"),
        )
    }

    @Test
    fun repairsTheCamerasNearMisses() {
        // 尧 for 烧, 酷 for 醋, 蝙 for 煸, 比 for 拌, 胸 for 腐.
        assertEquals("Braised whole fish", DishNameTranslator.translate("尧全鱼"))
        assertEquals("Peanuts in aged vinegar", DishNameTranslator.translate("老酷花生米"))
        assertEquals("Dry-fried shredded beef", DishNameTranslator.translate("干蝙牛肉丝"))
        assertEquals(
            "Cold tossed liangfen (mung-bean jelly)",
            DishNameTranslator.translate("比凉粉"),
        )
        assertEquals("Home-style tofu", DishNameTranslator.translate("家常豆胸"))
    }

    @Test
    fun collapsesTheSameDishPrintedTwiceOnOneLine() {
        // OCR joins two columns: the composer must not repeat the head.
        assertEquals("Long beans with pork", DishNameTranslator.translate("肉闷豆角 肉闷豆角"))
        assertEquals("Tomato with sugar", DishNameTranslator.translate("糖拌西红柿 糖拌西红柿"))
        // 牛娃 is a printed variant of 牛蛙.
        assertEquals("Bullfrog", DishNameTranslator.translate("脂牛娃"))
    }

    @Test
    fun keepsTheDishWhenTwoColumnsAreReadAsOneLine() {
        // The camera reads a dish with its neighbours' prices and headings:
        // the dish is the longest stretch the vocabulary knows.
        assertEquals("Roasted whole fish", DishNameTranslator.translate("山烤全鱼 L魏獻辣職"))
        assertEquals("Big-plate chicken with potatoes", DishNameTranslator.translate("天辣子鸡 未大盘鸡"))
        assertEquals(
            "Braised eggplant with long beans",
            DishNameTranslator.translate("東鸡翅 豆角烧茄子 凉菜篇 红烧排骨"),
        )
        assertEquals(
            "Tomato with sugar",
            DishNameTranslator.translate("糖拌西红柿 糖拌西红柿 红鱼块」"),
        )
    }

    @Test
    fun declinesNamesTheVocabularyDoesNotKnow() {
        assertNull("this line is OCR noise, not a dish", DishNameTranslator.translate("特色篇旅异大館皮"))
        assertNull("no Chinese food word here", DishNameTranslator.translate("L魏獻辣職"))
        assertNull("only Chinese names are composed", DishNameTranslator.translate("麻婆豆腐", "ja"))
        assertNull("too short to be a dish", DishNameTranslator.translate("鱼"))
        // The phrase model has nothing to translate in these, and would
        // invent food ("Can be thin"): the scan must not ask it.
        assertFalse(DishNameTranslator.recognizes("可龙生細"))
        assertFalse(DishNameTranslator.recognizes("L魏獻辣職"))
        assertTrue(DishNameTranslator.recognizes("小黄鱼"))
    }

    @Test
    fun readsTheHandedOverMenusCameraErrors() {
        // 肉 read as 内, 宫保 read as 言保, 煸 read as 编, 胗 read as 診,
        // 脊 read as 晉, 麦 read as 表: one stroke each.
        assertEquals("Shredded pork with potato", DishNameTranslator.translate("土豆内丝"))
        assertEquals("Sliced pork with lotus root", DishNameTranslator.translate("莲藕内片"))
        assertEquals("Kung pao tofu", DishNameTranslator.translate("言保豆腐"))
        assertEquals("Lightly fried pork loin", DishNameTranslator.translate("软炸里晉"))
        assertEquals("Garlic leaf lettuce", DishNameTranslator.translate("蒜茸油表菜"))
        assertEquals("Chicken gizzard with green chili", DishNameTranslator.translate("尖椒鸡診"))
        assertEquals("Dry-fried shredded beef", DishNameTranslator.translate("干编牛肉丝"))
        // A real dish printed correctly must not be repaired into its
        // neighbour: 黑椒牛柳 is black pepper, not the 杭椒牛柳 beside it.
        assertEquals("Beef fillet with black pepper", DishNameTranslator.translate("黑椒牛柳"))
        assertEquals("Shredded pork with pickled mustard greens", DishNameTranslator.translate("榨菜肉丝"))
        assertEquals("Stir-fried pork with cauliflower", DishNameTranslator.translate("菜花炒肉"))
        assertEquals("Vinegar-tossed cabbage", DishNameTranslator.translate("醋溜白菜"))
        assertEquals(
            "Green beans with preserved olive greens and minced pork",
            DishNameTranslator.translate("榄菜肉沫四季豆"),
        )
        // One misread glyph in a long name still leaves the dish whole.
        assertEquals(
            "Leaf lettuce with dace in black bean sauce",
            DishNameTranslator.translate("豆豉較鱼油麦菜"),
        )
    }

    @Test
    fun declinesHalfAReadDishInsteadOfNamingOneIngredient() {
        // 尖椒豆 is 尖椒豆角 or 尖椒土豆片 with its tail unread: "Green chili"
        // in the English column is a confident wrong answer.
        assertNull(DishNameTranslator.translate("尖椒豆"))
        // The same two words fully read are a dish.
        assertEquals("Green chili", DishNameTranslator.translate("尖椒"))
    }

    @Test
    fun readsTheJapaneseSushiCounter() {
        assertEquals("Tuna", DishNameTranslator.translate("まぐろ", "ja"))
        assertEquals("Bluefin tuna", DishNameTranslator.translate("本鮪", "ja"))
        assertEquals("Cucumber roll", DishNameTranslator.translate("かっぱ巻", "ja"))
        assertEquals("Tuna roll", DishNameTranslator.translate("鉄火巻", "ja"))
        assertEquals("Steamed shrimp", DishNameTranslator.translate("蒸しエビ", "ja"))
        assertEquals("Salmon roe", DishNameTranslator.translate("イクラ", "ja"))
        assertEquals("Scallop", DishNameTranslator.translate("ホタテ", "ja"))
        assertEquals("Wasabi", DishNameTranslator.translate("ワサビ", "ja"))
        // Katakana and hiragana are the same word to this list.
        assertEquals("Salmon", DishNameTranslator.translate("サーモン", "ja"))
        // Two names in one printed cell, with the order-form words after them.
        assertEquals(
            "Bluefin tuna, Lean tuna",
            DishNameTranslator.translate("本鮪 赤身|入り!抜き", "ja"),
        )
        // A name the list does not cover goes to the model.
        assertNull(DishNameTranslator.translate("焼き鳥", "ja"))
        // The labels of the order form's checkboxes are not dishes at all.
        assertNull(DishNameTranslator.translate("あり/なし", "ja"))
        assertNull(DishNameTranslator.translate("入り|抜き", "ja"))
        assertFalse(DishNameTranslator.recognizes("あり/なし", "ja"))
        assertTrue(DishNameTranslator.recognizes("焼き鳥", "ja"))
        assertTrue(DishNameTranslator.recognizes("麻婆豆腐", "zh"))
    }

    @Test
    fun printsTheMenuFromTheScreenshot() {
        // The 64-dish menu that started this: names as the camera read them.
        val names = listOf(
            "拌萝卜皮", "凉拌大拉皮", "肉沫酸豆角", "油炸花生米", "老酷花生米",
            "凉拌土豆丝", "香肝尖", "泡椒肝尖", "香菇肉片", "永煮肉", "水煮牛肉",
            "永意肥肠", "四川泡菜", "葱油笋丝", "老虎菜", "洞椒凤爪", "東童子鸡",
            "凉拌菠菜", "糖拌西红柿", "脂肥肠", "蒜泥白肉", "脂牛娃", "國魔芋鸭",
            "面土匪鸭", "干蝙牛肉丝", "肉闷豆角", "糖醋排骨", "比凉粉",
        )
        names.forEach { name ->
            println("$name -> ${DishNameTranslator.translate(name) ?: "—"}")
        }
    }
}
