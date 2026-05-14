package com.kanzati.prescriptioneye.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "CameraManager"

/**
 * Wraps CameraX to provide a clean interface for:
 *  - Binding the camera preview to a [PreviewView] in Compose
 *  - Capturing a high-resolution [Bitmap] on demand
 *
 * Not a Hilt-injected singleton because it holds a [LifecycleOwner]
 * reference. Create it in the Composable and remember {} it for the
 * lifetime of the screen.
 */
class CameraManager(private val context: Context) {

    private var imageCapture: ImageCapture? = null
    private var cameraProvider: ProcessCameraProvider? = null

    /**
     * Starts the camera preview.
     *
     * @param lifecycleOwner The Compose LocalLifecycleOwner.
     * @param previewView    The [PreviewView] inflated via AndroidView in Compose.
     */
    fun startCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView
    ) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

        cameraProviderFuture.addListener({
            val provider = cameraProviderFuture.get()
            cameraProvider = provider

            // Configure the preview use-case
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }

            // Configure high-quality image capture use-case
            imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .setJpegQuality(95)
                .build()

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            try {
                // Unbind any previous use-cases before rebinding
                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    imageCapture
                )
                Log.d(TAG, "Camera bound to lifecycle")
            } catch (e: Exception) {
                Log.e(TAG, "Camera binding failed", e)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    /**
     * Captures a photo and returns it as a corrected [Bitmap].
     *
     * The bitmap is rotation-corrected to match the display orientation
     * before it is passed to the Gemma vision model.
     *
     * @throws CameraNotReadyException if [startCamera] was never called.
     * @throws ImageCaptureException   if the hardware capture fails.
     */
    suspend fun capturePhoto(): Bitmap = suspendCancellableCoroutine { cont ->
        val capture = imageCapture
            ?: run {
                cont.resumeWithException(CameraNotReadyException())
                return@suspendCancellableCoroutine
            }

        capture.takePicture(
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val bitmap = image
                        .toBitmap()
                        .rotateToUpright(image.imageInfo.rotationDegrees)
                    image.close()
                    Log.d(TAG, "Photo captured: ${bitmap.width}x${bitmap.height}")
                    cont.resume(bitmap)
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.e(TAG, "Photo capture failed", exception)
                    cont.resumeWithException(exception)
                }
            }
        )
    }

    /** Unbinds all use-cases and releases camera resources. */
    fun release() {
        cameraProvider?.unbindAll()
        cameraProvider = null
        imageCapture = null
        Log.d(TAG, "Camera released")
    }

    // ── Extension helpers ─────────────────────────────────────────────────

    private fun Bitmap.rotateToUpright(rotationDegrees: Int): Bitmap {
        if (rotationDegrees == 0) return this
        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
    }
}

class CameraNotReadyException : Exception("Camera has not been started. Call startCamera() first.")
