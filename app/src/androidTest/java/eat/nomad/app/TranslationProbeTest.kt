package eat.nomad.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eat.nomad.app.translate.PhraseTranslator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * On-device translation probe. Not part of the app: it asks ML Kit to translate
 * printed names from the menus the app has struggled with and writes the pairs
 * to `ocr/translation.probe.txt` in the app's external files.
 *
 * Run with:
 *
 *   adb shell am instrument -w -e class eat.nomad.app.TranslationProbeTest \
 *       eat.nomad.app.test/androidx.test.runner.AndroidJUnitRunner
 */
@RunWith(AndroidJUnit4::class)
class TranslationProbeTest {

    @Test
    fun translatesPrintedNames() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val out = File(context.getExternalFilesDir(null), "ocr").apply { mkdirs() }
        val translator = PhraseTranslator()
        val report = StringBuilder()

        for ((lang, names) in SAMPLES) {
            val started = System.currentTimeMillis()
            val english = translator.translateAllWithin(names, lang, "en", 120_000)
            val elapsed = System.currentTimeMillis() - started
            report.appendLine("== $lang (${elapsed}ms) supported=${translator.supported(lang)}")
            if (english == null) {
                report.appendLine("   NO TRANSLATION")
            } else {
                names.zip(english).forEach { (local, en) -> report.appendLine("   $local -> $en") }
            }
        }

        File(out, "translation.probe.txt").writeText(report.toString())
        println(report)
        // A Latin menu and a Chinese menu must both come back in English.
        assertNotNull("French names must translate", translator.translateAllWithin(FRENCH, "fr", "en", 120_000))
        assertNotNull("Chinese names must translate", translator.translateAllWithin(CHINESE, "zh", "en", 120_000))
        val zh = translator.translateAllWithin(CHINESE, "zh", "en", 120_000)!!
        assertTrue("Chinese names must not come back unchanged", zh.any { it != CHINESE[zh.indexOf(it)] })
    }

    companion object {
        private val FRENCH = listOf("soupe de poisson", "homard grillé", "crabe mayonnaise", "lapin à la moutarde")
        private val GERMAN = listOf("Vorspeise", "Rindfleisch", "Kartoffelsalat", "Schweinebraten")
        private val SPANISH = listOf("pulpo a la gallega", "paella", "gazpacho", "jamón ibérico")
        private val CHINESE = listOf("麻婆豆腐", "鱼香肉丝", "宫保鸡丁", "红烧排骨")

        private val SAMPLES = listOf(
            "fr" to FRENCH,
            "de" to GERMAN,
            "es" to SPANISH,
            "zh" to CHINESE,
        )
    }
}
