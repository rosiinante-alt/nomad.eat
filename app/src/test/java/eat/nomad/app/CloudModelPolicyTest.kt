package eat.nomad.app

import eat.nomad.app.ai.CloudModelPolicy
import eat.nomad.app.ai.HybridAi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The cloud leg has to survive a moving catalogue and a moving answer size.
 * These are the rules that decide what happens next when the cloud says no.
 */
class CloudModelPolicyTest {

    @Test
    fun `a retired model is worth another name`() {
        assertTrue(CloudModelPolicy.isModelGone("This model models/gemini-3.8-flash is no longer available to new users"))
        assertTrue(CloudModelPolicy.isModelGone("models/gemini-x is not found for API version v1beta"))
        assertTrue(CloudModelPolicy.isModelGone("Unknown model: gemini-9"))
    }

    @Test
    fun `a refusal is not the model's fault, so no other name is tried`() {
        assertFalse(CloudModelPolicy.isModelGone("Firebase App Check token is invalid."))
        assertFalse(CloudModelPolicy.isModelGone("Permission denied on the service."))
        assertFalse(CloudModelPolicy.isModelGone("Unable to resolve host \"firebasevertexai.googleapis.com\""))
        assertFalse(CloudModelPolicy.isModelGone(null))
    }

    @Test
    fun `running out of room is a matter of size, not of the model`() {
        assertTrue(CloudModelPolicy.ranOutOfRoom("Content generation stopped. Reason: MAX_TOKENS"))
        assertTrue(CloudModelPolicy.ranOutOfRoom("the model hit its max tokens limit"))
        assertFalse(CloudModelPolicy.ranOutOfRoom("Permission denied on the service."))
        // A model that is gone is not a size problem.
        assertFalse(CloudModelPolicy.ranOutOfRoom("models/gemini-x is not found"))
    }

    @Test
    fun `there is always another name to try`() {
        val names = HybridAi.CLOUD_MODELS
        assertTrue(names.isNotEmpty())
        assertEquals(names.first(), HybridAi.CLOUD_MODEL)
        assertEquals(names.distinct().size, names.size)
    }

    @Test
    fun `the cloud is asked for more room than the phone`() {
        assertTrue(HybridAi.CLOUD_MAX_TOKENS > HybridAi.ON_DEVICE_MAX_TOKENS)
        assertTrue(HybridAi.CLOUD_RETRY_MAX_TOKENS > HybridAi.CLOUD_MAX_TOKENS)
    }
}
