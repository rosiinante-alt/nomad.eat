package eat.nomad.app

import eat.nomad.app.web.uniqueScanId
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A scan is named after the second it started in, which is how the journal
 * photo and its entry stay together. A traveller who fires twice in one second
 * — or a page that retries instantly — must not have the second scan overwrite
 * the first one's photo and journal entry.
 */
class ScanIdTest {

    @Test
    fun `the first scan of a second keeps the plain name`() {
        assertEquals("scan-1130-231130", uniqueScanId("scan-1130-231130") { false })
    }

    @Test
    fun `a second scan in the same second is numbered`() {
        assertEquals("scan-1130-231130-2", uniqueScanId("scan-1130-231130") { it == "scan-1130-231130" })
    }

    @Test
    fun `numbering skips names already taken`() {
        val taken = setOf("scan-1130-231130", "scan-1130-231130-2", "scan-1130-231130-3")
        assertEquals("scan-1130-231130-4", uniqueScanId("scan-1130-231130") { it in taken })
    }

    @Test
    fun `names stay usable as file names`() {
        val id = uniqueScanId("scan-1130-231130") { it == "scan-1130-231130" }
        assertEquals(id, id.replace(Regex("[^A-Za-z0-9._-]"), ""))
    }
}
