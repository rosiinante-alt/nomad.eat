package eat.nomad.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eat.nomad.app.web.ScanPipeline
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Runs the real scan pipeline over any photo pushed to
 * `/data/local/tmp/nomad-test/`, so a hand-over can be checked without a new
 * test per menu.
 *
 *   adb push menu.jpg /data/local/tmp/nomad-test/
 *   adb shell am instrument -w -e menu menu.jpg \
 *       eat.nomad.test/androidx.test.runner.AndroidJUnitRunner
 *
 * The report lands in `ocr/pipeline-<menu>.txt` inside the app's files.
 */
@RunWith(AndroidJUnit4::class)
class AnyMenuProbeTest {

    @Test
    fun scansThePushedMenu() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val args = InstrumentationRegistry.getArguments()
        val name = args.getString("menu") ?: "user-menu.jpg"
        val photo = File("/data/local/tmp/nomad-test/$name")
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
        File(out, "pipeline-${name.substringBeforeLast('.')}.txt").writeText(report.toString())
    }
}
