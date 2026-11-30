package eat.nomad.app

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eat.nomad.app.ai.Box
import eat.nomad.app.ai.LocalMenuDecoder
import eat.nomad.app.ai.MenuPage
import eat.nomad.app.ai.PageLine
import eat.nomad.app.ai.PageWord
import eat.nomad.app.ai.ScriptCensus
import eat.nomad.app.ocr.MenuTextRecognizer
import eat.nomad.app.translate.PhraseTranslator
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * On-device probe: what the CJK recognizers each read from a photographed
 * Chinese menu, and what the decoder makes of the read the app would pick.
 *
 * Not part of the app. Push the photos to /sdcard/Download/nomad-test/ and
 * run
 *
 *   adb shell am instrument -w -e class eat.nomad.app.CjkOcrProbeTest \
 *       eat.nomad.app.test/androidx.test.runner.AndroidJUnitRunner
 */
@RunWith(AndroidJUnit4::class)
class CjkOcrProbeTest {

    private val json = Json { prettyPrint = true }

    @Test
    fun capturesChineseMenus() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val out = File(context.getExternalFilesDir(null), "ocr").apply { mkdirs() }
        // /data/local/tmp is world-readable: it survives the ownership the
        // shell creates on an app's external directory after a reinstall.
        val photos = listOf(File("/data/local/tmp/nomad-test"), File(context.getExternalFilesDir(null), "nomad-test"))
            .firstOrNull { it.isDirectory }
            ?: File(context.getExternalFilesDir(null), "nomad-test")
        val recognizer = MenuTextRecognizer()

        var read = 0
        for (name in MENUS) {
            val photo = File(photos, "$name.png")
            if (!photo.exists()) continue
            val bitmap = BitmapFactory.decodeFile(photo.absolutePath) ?: continue
            read++

            val report = StringBuilder()
            report.appendLine("image=$name  ${bitmap.width}x${bitmap.height}")
            val runs = mutableListOf<Pair<String, eat.nomad.app.ocr.OcrResult>>()
            for (script in listOf("ja", "zh", "ko")) {
                val ocr = recognizer.recognizeDetailed(bitmap, script)
                if (ocr.lines.isEmpty()) continue
                val c = ScriptCensus.of(ocr.text)
                report.appendLine(
                    "pass=$script lines=${ocr.lines.size} chars=${ocr.text.length} " +
                        "census=${ScriptCensus.language(ocr.text)} han=${c.han} kana=${c.kana} " +
                        "hangul=${c.hangul} latin=${c.latin}",
                )
                report.appendLine("  first: ${ocr.lines.take(3).joinToString(" | ") { it.text }}")
                runs += script to ocr
            }
            if (runs.isEmpty()) continue
            // The app's rule: the page is written in the census of every pass
            // together, and the pass that read that script is the read.
            val pageScript = ScriptCensus.language(runs.joinToString("\n") { it.second.text })
            val chosen = runs.firstOrNull { it.first == pageScript } ?: runs.maxByOrNull { it.second.text.length }!!
            report.appendLine("pageScript=$pageScript chosen=${chosen.first}")

            // Replay exactly the page the app builds from that read.
            val page = MenuPage(
                chosen.second.lines.map { line ->
                    PageLine(
                        text = line.text,
                        box = Box(line.box.left, line.box.top, line.box.right, line.box.bottom),
                        words = line.words.map { word ->
                            PageWord(word.text, Box(word.box.left, word.box.top, word.box.right, word.box.bottom))
                        },
                    )
                },
            )
            File(out, "$name.page.json").writeText(json.encodeToString(page))
            val decoded = LocalMenuDecoder(PhraseTranslator()).apply { loggingEnabled = false }.decode(page)
            report.appendLine("lang=${decoded.menu.menuLanguage} dishes=${decoded.menu.dishes.size}")
            report.appendLine("--- dishes ---")
            decoded.menu.dishes.take(40).forEach { dish ->
                report.appendLine("${dish.localName} = ${dish.priceText} -> ${dish.englishName}")
            }
            File(out, "$name.decode.txt").writeText(report.toString())
        }
        recognizer.close()
        assertTrue("no CJK menu photo was readable — push them to /sdcard/Download/nomad-test/", read > 0)
    }

    companion object {
        private val MENUS = listOf("user-menu", "jp-menu", "user-menu3x", "jp-real", "hd-sichuan")
    }
}
