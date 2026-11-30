package eat.nomad.app

import eat.nomad.app.ai.ScriptCensus
import eat.nomad.app.translate.TranslationQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two rules that keep the English column honest.
 *
 * A page is classified by a census of its letters, so one misread glyph cannot
 * decide that a Chinese menu is Japanese — that is how a menu ended up with
 * its printed hanzi repeated in the English column. And a model answer only
 * reaches the English column when it is really a translation, not the printed
 * name handed back.
 */
class ScriptAndTranslationTest {

    @Test
    fun `one stray kana does not rename a Chinese page Japanese`() {
        // The four dishes are hanzi; the trailing ト is one misread glyph.
        assertEquals("zh", ScriptCensus.language("红烧排骨 宫保鸡丁 麻婆豆腐 ト"))
    }

    @Test
    fun `a Japanese page stays Japanese`() {
        assertEquals("ja", ScriptCensus.language("焼き鳥 唐揚げ ラーメン 定食"))
    }

    @Test
    fun `a Korean page is Korean even with hanja`() {
        assertEquals("ko", ScriptCensus.language("불고기 김치찌개 비빔밥"))
    }

    @Test
    fun `a menu in Urdu letters is Urdu, not Arabic`() {
        assertEquals("ur", ScriptCensus.language("چکن تکہ قیمہ کباب"))
    }

    @Test
    fun `a menu without Urdu letters is Arabic`() {
        assertEquals("ar", ScriptCensus.language("كبسة مندي شاورما"))
    }

    @Test
    fun `one and two letters do not decide a script`() {
        // "ト" alone is a misread, not a language.
        assertEquals("latin", ScriptCensus.language("Pizza Margherita ト"))
    }

    @Test
    fun `an English page with a few native names stays English`() {
        // A chain menu printed in English, with the Japanese name underneath.
        assertEquals("latin", ScriptCensus.language("Limited Oyako bowl only Chicken Bowl 親子丼"))
    }

    @Test
    fun `a translation is different from the printed name`() {
        assertTrue(TranslationQuality.isTranslation("红烧排骨", "Red-braised pork ribs"))
        assertTrue(TranslationQuality.isTranslation("Sopa de marisco", "Seafood soup"))
    }

    @Test
    fun `an answer in the source script is not a translation`() {
        assertFalse(TranslationQuality.isTranslation("红烧排骨", "紅燒排骨"))
        assertFalse(TranslationQuality.isTranslation("كبسة", "كبسة لحم"))
        assertFalse(TranslationQuality.isTranslation("红烧排骨", ""))
    }

    @Test
    fun `the printed name handed back is an echo, not a translation`() {
        assertTrue(TranslationQuality.isEcho("红烧排骨", " 红烧排骨 "))
        assertTrue(TranslationQuality.isEcho("Pizza", "pizza!"))
        assertFalse(TranslationQuality.isEcho("红烧排骨", "Red-braised pork"))
        assertFalse(TranslationQuality.isTranslation("Pizza", "pizza!"))
    }

    @Test
    fun `a parenthetical native name is still an English translation`() {
        assertTrue(TranslationQuality.isTranslation("麻婆豆腐", "Mapo tofu (麻婆豆腐)"))
    }
}
