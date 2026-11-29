package eat.nomad.app

import eat.nomad.app.ai.MenuNaming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A scanned menu has three possible names: the one the cloud read, the one
 * printed on the page, and the description the cloud wrote about the place.
 * Only the first two are names.
 */
class MenuNamingTest {

    @Test
    fun `the name the cloud read wins`() {
        assertEquals(
            "La Bodega de Pepe",
            MenuNaming.choose("La Bodega de Pepe", "La-Bedaga de TPepe", "Traditional Spanish restaurant"),
        )
    }

    @Test
    fun `the printed name stands in when the cloud found none`() {
        assertEquals(
            "La-Bedaga de TPepe",
            MenuNaming.choose("", "La-Bedaga de TPepe", "Traditional Spanish restaurant"),
        )
    }

    @Test
    fun `a description is better than no name at all`() {
        val name = MenuNaming.choose(null, null, "Traditional Spanish restaurant offering a multi-course menu")
        assertTrue(name.startsWith("Traditional Spanish restaurant"))
        assertTrue(name.length <= 48)
    }

    @Test
    fun `a menu with no name still has one`() {
        assertEquals("Scanned menu", MenuNaming.choose("", "", ""))
    }
}
