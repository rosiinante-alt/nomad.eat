package eat.nomad.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eat.nomad.app.web.ScanPipeline
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * End-to-end probe of a photographed menu through the real scan pipeline:
 * OCR pass selection, language classification, the dish vocabulary and the
 * journal entry the page will read.
 *
 * Not part of the app. Push the photo to
 * `/data/local/tmp/nomad-test/chinese-menu.png` and run
 *
 *   adb shell am instrument -w -e class eat.nomad.app.ScanPipelineProbeTest \
 *       eat.nomad.test/androidx.test.runner.AndroidJUnitRunner
 */
@RunWith(AndroidJUnit4::class)
class ScanPipelineProbeTest {

    @Test
    fun scansAChineseMenuInEnglish() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val photo = File("/data/local/tmp/nomad-test/chinese-menu.png")
        assertTrue("push the menu photo to ${photo.absolutePath}", photo.exists())

        val result = ScanPipeline(context).scan(photo.readBytes())
        val menu = result.menu

        val report = StringBuilder()
        report.appendLine("name=${menu.name}")
        report.appendLine("lang=${menu.lang} langPair=${menu.langPair} pending=${menu.englishPending}")
        report.appendLine("source=${result.source} dishes=${menu.dishes.size}")
        menu.dishes.forEach { dish ->
            report.appendLine("${dish.localName} = ${dish.priceText} -> ${dish.englishName}")
        }
        val out = File(context.getExternalFilesDir(null), "ocr").apply { mkdirs() }
        File(out, "pipeline-chinese.txt").writeText(report.toString())

        assertEquals("a Chinese menu is not Japanese", "zh", menu.lang)
        // The vocabulary reads a clean dish on its own line...
        val ribs = menu.dishes.first { it.localName == "糖醋排骨" }
        assertEquals("Sweet and sour pork ribs", ribs.englishName)
        // ...and a dish the camera joined to its neighbours' cells.
        val peanuts = menu.dishes.first { it.localName.startsWith("油炸花生米") }
        assertEquals("Deep-fried peanuts", peanuts.englishName)
        val translated = menu.dishes.count { it.kind == "dish" && it.englishName != it.localName }
        assertTrue("most dishes should read in English: $report", translated >= 15)
    }
}
