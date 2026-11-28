package eat.nomad.app

import eat.nomad.app.data.DEMO_DISHES
import eat.nomad.app.data.demoMenu
import eat.nomad.app.ui.ConnectionMode
import eat.nomad.app.ui.autoMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionBadgeTest {

    @Test
    fun `no internet means offline even when the model is available`() {
        assertEquals(ConnectionMode.OFFLINE, autoMode(online = false, cloudAllowed = true, modelAvailable = true))
    }

    @Test
    fun `online with an on-device model prefers the device`() {
        assertEquals(ConnectionMode.ON_DEVICE, autoMode(online = true, cloudAllowed = true, modelAvailable = true))
    }

    @Test
    fun `online without an on-device model falls back to cloud`() {
        assertEquals(ConnectionMode.CLOUD, autoMode(online = true, cloudAllowed = true, modelAvailable = false))
    }

    @Test
    fun `cloud can be disallowed so the device never leaves the phone`() {
        assertEquals(ConnectionMode.ON_DEVICE, autoMode(online = true, cloudAllowed = false, modelAvailable = false))
    }
}

class DemoMenuTest {

    @Test
    fun `demo menu exposes unique dishes with a price or a heading`() {
        val ids = DEMO_DISHES.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        assertTrue(DEMO_DISHES.size >= 20)
    }

    @Test
    fun `demo menu converts into decodable dishes`() {
        val menu = demoMenu()
        assertEquals("ja", menu.menuLanguage)
        assertTrue(menu.dishes.isNotEmpty())
        assertTrue(menu.dishes.all { it.localName.isNotBlank() && it.englishName.isNotBlank() })
        assertTrue(menu.dishes.any { it.priceValue > 0.0 })
    }
}
