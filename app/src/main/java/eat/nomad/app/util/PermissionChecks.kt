package eat.nomad.app.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import kotlinx.serialization.Serializable

/**
 * Runtime permission pre-checks for cross-device compatibility.
 * Use these before attempting camera OCR, microphone STT, or file operations.
 */
object PermissionChecks {

    /**
     * Returns true if the app has permission to record audio for speech recognition.
     * On devices without a microphone, the permission may be granted but the feature
     * will still fail — check hardware with [hasMicrophone].
     */
    fun canUseRecordAudio(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Returns true if the app has permission to access the camera for menu scanning.
     * On devices without a camera, the permission may be granted but the feature
     * will still fail — check hardware with [hasCamera].
     */
    fun canUseCamera(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Returns true if the app has permission to access network state.
     * Required for model/translation pack downloads and cloud AI fallback.
     */
    fun canAccessNetwork(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_NETWORK_STATE) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Returns true if the device has a camera hardware component.
     * Does not check permissions — use [canUseCamera] for that.
     * Some devices (tablets, old phones) lack this.
     */
    fun hasCamera(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA)

    /**
     * Returns true if the device has a microphone hardware component.
     * Does not check permissions — use [canUseRecordAudio] for that.
     * Some devices (older Xiaomi/OnePlus) may lack this or report it incorrectly.
     */
    fun hasMicrophone(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)

    /**
     * Plain-data snapshot for crash reports and debug panels.
     */
    @Serializable
    data class CapabilityStatus(
        val canRecord: Boolean,
        val canCamera: Boolean,
        val canNetwork: Boolean,
        val hasCamera: Boolean,
        val hasMicrophone: Boolean,
    )

    /**
     * Returns a snapshot of all permission and hardware capabilities.
     * Safe to call on any thread and never throws.
     */
    fun capabilityStatus(context: Context): CapabilityStatus = CapabilityStatus(
        canRecord = canUseRecordAudio(context),
        canCamera = canUseCamera(context),
        canNetwork = canAccessNetwork(context),
        hasCamera = hasCamera(context),
        hasMicrophone = hasMicrophone(context),
    )
}
