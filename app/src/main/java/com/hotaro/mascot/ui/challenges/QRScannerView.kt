package com.hotaro.mascot.ui.challenges

import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors

@Composable
fun QRScannerView(onQrDetected: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    val zxingReader = remember {
        MultiFormatReader().apply {
            setHints(
                mapOf(
                    DecodeHintType.POSSIBLE_FORMATS to listOf(
                        BarcodeFormat.QR_CODE,
                        BarcodeFormat.DATA_MATRIX,
                        BarcodeFormat.AZTEC,
                        BarcodeFormat.EAN_13,
                        BarcodeFormat.CODE_128
                    ),
                    DecodeHintType.TRY_HARDER to true
                )
            )
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val mainExecutor = ContextCompat.getMainExecutor(ctx)
            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()

                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }

                val imageAnalysis = ImageAnalysis.Builder()
                    .setTargetResolution(Size(1280, 720))
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also {
                        it.setAnalyzer(analysisExecutor) { imageProxy ->
                            val decoded = decodeWithZxing(zxingReader, imageProxy)
                            imageProxy.close()
                            if (!decoded.isNullOrBlank()) {
                                mainExecutor.execute {
                                    onQrDetected(decoded)
                                }
                            }
                        }
                    }

                val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                try {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview,
                        imageAnalysis
                    )
                } catch (_: Exception) {
                    // Handle camera bind failure gracefully
                }
            }, mainExecutor)
            previewView
        }
    )
}

private fun decodeWithZxing(reader: MultiFormatReader, imageProxy: ImageProxy): String? {
    val plane = imageProxy.planes.firstOrNull() ?: return null
    val buffer = plane.buffer
    val data = ByteArray(buffer.remaining())
    buffer.get(data)

    val width = imageProxy.width
    val height = imageProxy.height
    val rowStride = plane.rowStride

    val luminanceData = if (rowStride == width) {
        data
    } else {
        ByteArray(width * height).also { compact ->
            for (y in 0 until height) {
                val srcOffset = y * rowStride
                if (srcOffset + width <= data.size) {
                    System.arraycopy(data, srcOffset, compact, y * width, width)
                }
            }
        }
    }

    // Try standard orientation first, then 90-degree rotated if needed
    val source = PlanarYUVLuminanceSource(
        luminanceData,
        width,
        height,
        0,
        0,
        width,
        height,
        false
    )
    return tryDecode(reader, source) ?: run {
        val rotated = rotateYuv90(luminanceData, width, height)
        val rotatedSource = PlanarYUVLuminanceSource(
            rotated,
            height,
            width,
            0,
            0,
            height,
            width,
            false
        )
        tryDecode(reader, rotatedSource)
    }
}

private fun tryDecode(reader: MultiFormatReader, source: PlanarYUVLuminanceSource): String? {
    return try {
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        val result = reader.decodeWithState(bitmap)
        result.text
    } catch (_: Exception) {
        null
    } finally {
        reader.reset()
    }
}

private fun rotateYuv90(data: ByteArray, width: Int, height: Int): ByteArray {
    val rotated = ByteArray(width * height)
    for (y in 0 until height) {
        for (x in 0 until width) {
            rotated[x * height + (height - y - 1)] = data[y * width + x]
        }
    }
    return rotated
}
