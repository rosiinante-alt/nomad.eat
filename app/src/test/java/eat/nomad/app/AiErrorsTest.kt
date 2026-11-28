package eat.nomad.app

import eat.nomad.app.ai.AiErrors
import eat.nomad.app.ui.SpeakUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class AiErrorsTest {

    @Test
    fun `app check failures point at the debug token and keep the offline path alive`() {
        val message = AiErrors.friendly(
            IllegalStateException("Firebase App Check token is invalid.")
        )
        assertTrue(message.contains("App Check"))
        assertTrue(message.contains("docs/FIREBASE_SETUP.md"))
        assertTrue(message.contains("offline path still works"))
    }

    @Test
    fun `network failures suggest the offline model`() {
        val message = AiErrors.friendly(IOException("No network"))
        assertTrue(message.contains("offline model"))
    }

    @Test
    fun `an unknown failure still returns something readable`() {
        val message = AiErrors.friendly(IllegalStateException("something odd happened"))
        assertTrue(message.isNotBlank())
        assertEquals(message, AiErrors.friendly(IllegalStateException("something odd happened")))
    }
}

class SpeakUiStateTest {

    @Test
    fun `a fresh state has not started speaking`() {
        val state = SpeakUiState()
        assertEquals(-1, state.active)
        assertEquals(false, state.started)
        assertEquals(0, state.elapsed)
    }

    @Test
    fun `reset clears the speaking progress so a new order starts from the top`() {
        val state = SpeakUiState()
        state.active = 2
        state.started = true
        state.stopped = true
        state.voiceMissing = true
        state.elapsed = 9

        state.reset()

        assertEquals(-1, state.active)
        assertEquals(false, state.started)
        assertEquals(false, state.stopped)
        assertEquals(false, state.voiceMissing)
        assertEquals(0, state.elapsed)
    }
}
