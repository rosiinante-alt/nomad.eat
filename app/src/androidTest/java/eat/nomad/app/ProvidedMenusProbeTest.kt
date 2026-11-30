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
 * Real menus handed over for a manual check, run through the same pipeline the
 * camera uses. Push the photos to `/data/local/tmp/nomad-test/` and run
 *
 *   adb shell am instrument -w -e class eat.nomad.app.ProvidedMenusProbeTest \
 *       eat.nomad.test/androidx.test.runner.AndroidJUnitRunner
 *
 * Each report lands in `ocr/pipeline-<name>.txt` inside the app's external
 * files directory, which is where the other probes leave theirs.
 */
@RunWith(AndroidJUnit4::class)
class ProvidedMenusProbeTest {

    private suspend fun scan(photoName: String, reportName: String): String {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val photo = File("/data/local/tmp/nomad-test/$photoName")
        assertTrue("push the menu photo to ${photo.absolutePath}", photo.exists())

        val result = ScanPipeline(context).scan(photo.readBytes())
        val menu = result.menu

        val report = StringBuilder()
        report.appendLine("name=${menu.name}")
        report.appendLine("lang=${menu.lang} langPair=${menu.langPair} pending=${menu.englishPending}")
        report.appendLine("source=${result.source} dishes=${menu.dishes.size}")
        menu.dishes.forEach { dish ->
            report.appendLine("${dish.kind} | ${dish.localName} = ${dish.priceText} -> ${dish.englishName}")
        }
        val out = File(context.getExternalFilesDir(null), "ocr").apply { mkdirs() }
        File(out, reportName).writeText(report.toString())
        return report.toString()
    }

    @Test
    fun scansTheHandedOverChineseMenu() = runBlocking {
        val report = scan("user-menu.jpg", "pipeline-user-menu.txt")
        val dishLines = report.lineSequence().filter { it.startsWith("dish |") }.toList()
        val lines = dishLines.size
        val translated = dishLines.count { line ->
            val local = line.substringAfter("| ").substringBefore(" = ")
            val english = line.substringAfter("-> ")
            english.isNotBlank() && english != local
        }
        assertTrue("the menu is Chinese:\n$report", report.contains("lang=zh"))
        assertTrue("the page has dishes:\n$report", lines >= 20)
        assertTrue("most dishes read in English ($translated/$lines):\n$report", translated >= lines * 3 / 4)
    }

    @Test
    fun scansTheJapaneseMenu() = runBlocking {
        val report = scan("jp-real.png", "pipeline-japanese.txt")
        assertTrue("the menu is Japanese:\n$report", report.contains("lang=ja"))
        assertTrue("the page has dishes:\n$report", report.lineSequence().count { it.startsWith("dish |") } >= 10)
        val dishLines = report.lineSequence().filter { it.startsWith("dish |") }.toList()
        val translated = dishLines.count { line ->
            val local = line.substringAfter("| ").substringBefore(" = ")
            val english = line.substringAfter("-> ")
            english.isNotBlank() && english != local
        }
        assertTrue("the Japanese names read in English ($translated/${dishLines.size}):\n$report", translated >= 5)
    }
}
