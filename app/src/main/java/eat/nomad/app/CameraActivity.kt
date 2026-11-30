package eat.nomad.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraProvider
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import eat.nomad.app.ocr.MenuTextRecognizer
import eat.nomad.app.translate.PhraseTranslator
import eat.nomad.nomadddd.ocr.OcrTranslationPipeline
import eat.nomad.nomadddd.ui.TranslatedMenuScreen
import kotlinx.coroutines.runBlocking

/**
 * Camera activity that:
 * 1. Requests camera permission
 * 2. Shows CameraX preview
 * 3. Captures a frame on user tap
 * 4. Runs OcrTranslationPipeline
 * 5. Displays result in TranslatedMenuScreen
 */
class CameraActivity : ComponentActivity() {

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                setupCamera()
            } else {
                Log.w(TAG, "Camera permission denied")
                finish()
            }
        }

    private var imageCapture: ImageCapture? = null
    private var previewView: PreviewView? = null
    private lateinit var pipeline: OcrTranslationPipeline
    private var isProcessing = mutableStateOf(false)
    private var translatedBitmap = mutableStateOf<Bitmap?>(null)
    private var translatedLines = mutableStateOf<List<String>>(emptyList())
    private var sourceLanguage = mutableStateOf("Unknown")
    private var errorCount = mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize pipeline with dependencies
        val recognizer = MenuTextRecognizer()
        val translator = PhraseTranslator()
        pipeline = OcrTranslationPipeline(recognizer, translator)

        setContent {
            CameraActivityScreen(
                isProcessing = isProcessing,
                translatedBitmap = translatedBitmap,
                translatedLines = translatedLines,
                sourceLanguage = sourceLanguage,
                errorCount = errorCount,
                onBackClick = { finish() }
            )

            LaunchedEffect(Unit) {
                if (!hasPermission(Manifest.permission.CAMERA)) {
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                } else {
                    setupCamera()
                }
            }
        }
    }

    @Composable
    private fun CameraActivityScreen(
        isProcessing: MutableState<Boolean>,
        translatedBitmap: MutableState<Bitmap?>,
        translatedLines: MutableState<List<String>>,
        sourceLanguage: MutableState<String>,
        errorCount: MutableState<Int>,
        onBackClick: () -> Unit
    ) {
        val bitmap = remember { translatedBitmap }
        val lines = remember { translatedLines }
        val lang = remember { sourceLanguage }
        val errors = remember { errorCount }

        if (bitmap.value != null) {
            TranslatedMenuScreen(
                bitmap = bitmap.value!!,
                translatedLines = lines.value,
                sourceLanguage = lang.value,
                errorCount = errors.value,
                onBackClick = onBackClick
            )
        } else if (isProcessing.value) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
                Text("Translating menu...")
            }
        } else {
            CameraPreviewScreen()
        }
    }

    @Composable
    private fun CameraPreviewScreen() {
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { context ->
                    PreviewView(context).apply {
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    }.also { pv ->
                        previewView = pv
                        setupPreview(pv)
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = {
                            captureFrame()
                        })
                    }
            )
            IconButton(
                onClick = { finish() },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                "Tap to capture",
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            )
        }
    }
    
    private fun setupPreview(previewView: PreviewView) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener(
            {
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    
                    imageCapture = ImageCapture.Builder().build()
                    
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        this as LifecycleOwner,
                        androidx.camera.core.CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageCapture!!
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Camera setup failed", e)
                }
            },
            ContextCompat.getMainExecutor(this)
        )
    }

    private fun handleFrameCapture(bitmap: Bitmap) {
        isProcessing.value = true
        Thread {
            try {
                val result = runBlocking {
                    pipeline.translateInPlace(bitmap, targetLanguage = "en")
                }
                runOnUiThread {
                    translatedBitmap.value = result.bitmap
                    translatedLines.value = result.lines.map { it.translatedText }
                    sourceLanguage.value = result.sourceLanguage
                    errorCount.value = result.errorCount
                    isProcessing.value = false
                }
            } catch (e: Exception) {
                Log.e(TAG, "OCR translation failed", e)
                runOnUiThread { isProcessing.value = false }
            }
        }.start()
    }

    private fun setupCamera() {
        // Camera setup is handled in setupPreview during Compose rendering
    }

    private fun captureFrame() {
        val capture = imageCapture ?: return
        val file = kotlin.io.path.createTempFile().toFile()
        
        val outputOptions = ImageCapture.OutputFileOptions.Builder(file).build()
        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    Log.d(TAG, "Image saved: ${file.absolutePath}")
                    val bitmap = android.graphics.BitmapFactory.decodeFile(file.absolutePath)
                    if (bitmap != null) {
                        handleFrameCapture(bitmap)
                    } else {
                        Log.e(TAG, "Failed to decode bitmap from file")
                    }
                    file.delete()
                }
                
                override fun onError(exception: ImageCaptureException) {
                    Log.e(TAG, "Image capture failed", exception)
                }
            }
        )
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    companion object {
        private const val TAG = "CameraActivity"
    }
}
