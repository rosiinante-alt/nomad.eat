package eat.nomad.app

import eat.nomad.app.web.ScanStage
import eat.nomad.app.web.ScanStages
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The scan screen shows what the phone is actually doing. These are the rules
 * that keep it honest: three stages, reported once each, never backwards — so
 * "Arranging courses…" can only ever appear while the menu is being arranged.
 */
class ScanStagesTest {

    private fun record(): Pair<ScanStages, MutableList<String>> {
        val seen = mutableListOf<String>()
        return ScanStages { seen += it } to seen
    }

    @Test
    fun `reports the stages the screen knows by name`() {
        assertEquals("reading", ScanStage.Reading.wire)
        assertEquals("translating", ScanStage.Translating.wire)
        assertEquals("arranging", ScanStage.Arranging.wire)
        assertEquals(
            listOf(ScanStage.Reading, ScanStage.Translating, ScanStage.Arranging),
            ScanStage.entries.toList(),
        )
    }

    @Test
    fun `a normal scan reports each stage once, in order`() {
        val (stages, seen) = record()
        stages.report(ScanStage.Reading)
        stages.report(ScanStage.Translating)
        stages.report(ScanStage.Arranging)
        assertEquals(listOf("reading", "translating", "arranging"), seen)
    }

    @Test
    fun `a repeated stage is not reported twice`() {
        val (stages, seen) = record()
        stages.report(ScanStage.Reading)
        stages.report(ScanStage.Reading)
        assertEquals(listOf("reading"), seen)
    }

    @Test
    fun `the phone never reports backwards`() {
        val (stages, seen) = record()
        stages.report(ScanStage.Arranging)
        stages.report(ScanStage.Reading)
        stages.report(ScanStage.Translating)
        assertEquals(listOf("arranging"), seen)
    }

    @Test
    fun `a reporter that throws cannot break the scan`() {
        val stages = ScanStages { error("the page went away") }
        stages.report(ScanStage.Reading)
        stages.report(ScanStage.Translating)
    }
}
