package eat.nomad.app

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eat.nomad.app.ai.Box
import eat.nomad.app.ai.LocalMenuDecoder
import eat.nomad.app.ai.MenuPage
import eat.nomad.app.ai.PageLine
import eat.nomad.app.ai.PageWord
import eat.nomad.app.ocr.ArabicTextRecognizer
import eat.nomad.app.translate.PhraseTranslator
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * On-device OCR probe. Not part of the app: it reads the Arabic menu photos
 * pushed to /sdcard/Download/nomad-test/, runs the offline Arabic recognizer,
 * and writes the captured page (as a JVM-replayable fixture) plus what the
 * decoder made of it. Run on an emulator/phone with
 *
 *   adb shell am instrument -w -e class eat.nomad.app.ArabicOcrProbeTest \
 *       eat.nomad.app.test/androidx.test.runner.AndroidJUnitRunner
 */
@RunWith(AndroidJUnit4::class)
class ArabicOcrProbeTest {

    private val json = Json { prettyPrint = true }

    @Test
    fun capturesArabicMenus() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val out = File(context.getExternalFilesDir(null), "ocr").apply { mkdirs() }
        val photos = File(context.getExternalFilesDir(null), "nomad-test")
        val recognizer = ArabicTextRecognizer(context)

        var read = 0
        for (name in MENUS) {
            val photo = File(photos, "$name.png")
            if (!photo.exists()) continue
            val bitmap = BitmapFactory.decodeFile(photo.absolutePath) ?: continue
            val ocr = recognizer.recognize(bitmap)
            if (ocr.lines.isEmpty()) continue
            read++

            val page = MenuPage(
                ocr.lines.map { line ->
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

            val decoded = LocalMenuDecoder(PhraseTranslator()).apply {
                loggingEnabled = false
            }.decode(page)
            val report = buildString {
                appendLine("image=$name  ${bitmap.width}x${bitmap.height}  lines=${ocr.lines.size}")
                appendLine("lang=${decoded.menu.menuLanguage}  context=${decoded.menu.restaurantContext}")
                appendLine("--- OCR lines ---")
                ocr.lines.forEach { appendLine("[${it.box.left},${it.box.top}] ${it.text}") }
                appendLine("--- sections ---")
                decoded.menu.sections.forEach { appendLine("${it.localName} -> ${it.englishName}") }
                appendLine("--- dishes ---")
                decoded.menu.dishes.forEach { appendLine("${it.localName} = ${it.priceText}  [${decoded.kinds[decoded.menu.dishes.indexOf(it)]}]") }
            }
            File(out, "$name.decode.txt").writeText(report)
        }
        assertTrue("no Arabic menu photo was readable — push them to /sdcard/Download/nomad-test/", read > 0)
    }

    companion object {
        private val MENUS = listOf("sohag-pizza", "manakish", "gulf-family", "yemeni-breakfast", "urdu-spiral")
    }
}
