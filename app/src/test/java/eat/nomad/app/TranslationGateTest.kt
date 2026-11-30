package eat.nomad.app

import eat.nomad.app.ai.LocalMenuDecoder
import eat.nomad.app.ai.MenuPage
import eat.nomad.app.translate.PhraseTranslator
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Translation must never silently show the printed name as the English one.
 *
 * ML Kit downloads a ~30 MB model the first time it sees a language pair. The
 * scan spends a bounded window (30 s) fetching it, then hands the page what
 * it has: translated names when the pack arrived, the printed names plus an
 * honest "still downloading" flag when it did not. The pack finishes in the
 * background and the menu is rewritten in place, so the wait is once per
 * language, not once per menu.
 */
class TranslationGateTest {

    @Test
    fun `an empty menu asks for nothing`() = runBlocking {
        assertEquals(emptyList<String>(), PhraseTranslator().translateAllIfReady(emptyList(), "ja", "en"))
    }

    @Test
    fun `an English menu needs no model at all`() = runBlocking {
        assertEquals(
            listOf("Grilled shrimp", "Fish soup"),
            PhraseTranslator().translateAllIfReady(listOf("Grilled shrimp", "Fish soup"), "en", "en"),
        )
    }

    @Test
    fun `a pair that is not on the phone answers immediately instead of downloading`() = runBlocking {
        // No model manager on a host JVM: the gate must answer "not ready"
        // rather than block, download, or throw.
        assertNull(PhraseTranslator().translateAllIfReady(listOf("焼き鳥", "味噌汁"), "ja", "en"))
    }

    @Test
    fun `a missing pair is fetched only inside the scan budget`() = runBlocking {
        // The one scan that meets a new language pays for the model, but a
        // budget it cannot beat must come back with "not translated" — never
        // hold the scan screen and never throw.
        val started = System.currentTimeMillis()
        val result = PhraseTranslator().translateAllWithin(listOf("焼き鳥", "味噌汁"), "ja", "en", 2_000)
        assertNull(result)
        assertTrue("budget must be honoured", System.currentTimeMillis() - started < 5_000)
    }

    @Test
    fun `a decoded menu reports whether it got translated`() = runBlocking {
        val page = Json { ignoreUnknownKeys = true }
            .decodeFromString(MenuPage.serializer(), File("src/test/resources/s24-chinese.json").readText())
        val decoder = LocalMenuDecoder(PhraseTranslator()).apply { loggingEnabled = false }

        val result = decoder.decode(page)

        // The printed names survive either way — that is what the traveller
        // photographs — and the flag tells the scan to fetch the model for the
        // next menu instead of making this one wait.
        assertFalse("nothing on the phone to translate with", result.translated)
        assertEquals(result.menu.dishes.size, result.lineIndex.size)
        val ribs = result.menu.dishes.first { it.localName == "红烧排骨" }
        // The dish vocabulary needs no model at all: a Chinese menu reads in
        // English even when the pack is missing, and only the names it does
        // not know wait for the phrase model.
        assertEquals("Red-braised pork ribs", ribs.englishName)
    }
}
