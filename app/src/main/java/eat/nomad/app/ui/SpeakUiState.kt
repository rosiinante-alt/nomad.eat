package eat.nomad.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Speaking state for the order.
 *
 * It is owned by the activity (not by the screen) so that navigating to
 * "Show to waiter" and back does not restart the order from the first line.
 */
class SpeakUiState {
    /** Index of the segment currently being spoken, -1 before the start. */
    var active by mutableStateOf(-1)
    var started by mutableStateOf(false)
    var stopped by mutableStateOf(false)
    var voiceMissing by mutableStateOf(false)
    var elapsed by mutableStateOf(0)

    fun reset() {
        active = -1
        started = false
        stopped = false
        voiceMissing = false
        elapsed = 0
    }
}
