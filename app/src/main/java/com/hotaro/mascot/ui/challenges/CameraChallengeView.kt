package com.hotaro.mascot.ui.challenges

import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.task.core.vision.ImageProcessingOptions
import org.tensorflow.lite.task.vision.classifier.ImageClassifier
import java.util.concurrent.Executors

@Composable
fun CameraChallengeView(targetObject: String, onObjectDetected: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    val classifier = remember(context) {
        try {
            val options = ImageClassifier.ImageClassifierOptions.builder()
                .setMaxResults(5)
                .setScoreThreshold(0.25f)
                .build()
            ImageClassifier.createFromFileAndOptions(context, "mobilenet_v1.tflite", options)
        } catch (_: Exception) {
            null
        }
    }

    DisposableEffect(classifier) {
        onDispose {
            try {
                classifier?.close()
            } catch (_: Exception) {}
        }
    }

    // Pair of (Label Name, Confidence Percentage)
    val currentTopMatch = remember { mutableStateOf<Pair<String, Int>?>(null) }
    val hasDetected = remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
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
                        .setTargetResolution(Size(640, 480))
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also {
                            it.setAnalyzer(analysisExecutor) { imageProxy ->
                                processImageWithTflite(
                                    classifier = classifier,
                                    imageProxy = imageProxy,
                                    targetObject = targetObject,
                                    alreadyDetected = hasDetected.value,
                                    onObjectDetected = {
                                        if (!hasDetected.value) {
                                            hasDetected.value = true
                                            mainExecutor.execute { onObjectDetected() }
                                        }
                                    },
                                    onTopLabelDetected = { topLabel ->
                                        mainExecutor.execute { currentTopMatch.value = topLabel }
                                    }
                                )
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
                        // Handle exception
                    }
                }, mainExecutor)
                previewView
            }
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 48.dp, start = 16.dp, end = 16.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.Black.copy(alpha = 0.7f),
                modifier = Modifier.wrapContentSize()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    val match = currentTopMatch.value
                    if (match != null) {
                        val isTargetMatch = matchesTargetObject(match.first, targetObject)
                        val color = if (isTargetMatch) Color(0xFF4CAF50) else Color.White
                        Text(
                            text = "${match.first}: ${match.second}% Match",
                            color = color,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    } else {
                        Text("Scanning...", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Find: $targetObject",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

private fun processImageWithTflite(
    classifier: ImageClassifier?,
    imageProxy: ImageProxy,
    targetObject: String,
    alreadyDetected: Boolean,
    onObjectDetected: () -> Unit,
    onTopLabelDetected: (Pair<String, Int>?) -> Unit
) {
    try {
        if (classifier == null || alreadyDetected) return

        val bitmap = imageProxy.toBitmap()
        val tensorImage = TensorImage.fromBitmap(bitmap)
        val orientation = when (imageProxy.imageInfo.rotationDegrees) {
            90 -> ImageProcessingOptions.Orientation.RIGHT_TOP
            180 -> ImageProcessingOptions.Orientation.BOTTOM_RIGHT
            270 -> ImageProcessingOptions.Orientation.LEFT_BOTTOM
            else -> ImageProcessingOptions.Orientation.TOP_LEFT
        }
        val processingOptions = ImageProcessingOptions.builder()
            .setOrientation(orientation)
            .build()

        val results = classifier.classify(tensorImage, processingOptions)
        val categories = results.firstOrNull()?.categories.orEmpty()
        val topCategory = categories.maxByOrNull { it.score }

        if (topCategory != null) {
            val cleanLabel = topCategory.label.ifBlank { topCategory.displayName }
            val percentage = (topCategory.score * 100).toInt()
            onTopLabelDetected(Pair(cleanLabel, percentage))
        } else {
            onTopLabelDetected(null)
        }

        val found = categories.any { category ->
            val label = category.label.ifBlank { category.displayName }
            matchesTargetObject(label, targetObject) && category.score >= 0.45f
        }
        if (found) {
            onObjectDetected()
        }
    } catch (_: Exception) {
        // Ignore transient frame classification error
    } finally {
        imageProxy.close()
    }
}

private fun matchesTargetObject(detectedLabel: String, targetObject: String): Boolean {
    val label = detectedLabel.lowercase()
    val target = targetObject.lowercase()
    if (label.contains(target) || target.contains(label)) return true

    val synonyms = mapOf(
        "mug" to listOf("coffee mug", "cup", "espresso"),
        "cup" to listOf("coffee mug", "measuring cup", "cup"),
        "sink" to listOf("washbasin", "washbowl", "sink"),
        "chair" to listOf("folding chair", "rocking chair", "armchair", "studio couch", "barber chair"),
        "keyboard" to listOf("computer keyboard", "typewriter keyboard", "space bar"),
        "shoe" to listOf("running shoe", "sneaker", "sandal", "loafers", "cowboy boot"),
        "laptop" to listOf("notebook", "laptop"),
        "television" to listOf("television", "monitor", "screen", "home theater"),
        "bottle" to listOf("water bottle", "pop bottle", "beer bottle", "wine bottle", "pill bottle"),
        "spoon" to listOf("wooden spoon", "ladle"),
        "plate" to listOf("plate", "platter"),
        "bed" to listOf("four-poster", "quilt", "crib"),
        "book" to listOf("book jacket", "bookcase", "notebook"),
        "pen" to listOf("ballpoint", "fountain pen", "quill"),
        "cat" to listOf("tabby", "tiger cat", "persian cat", "siamese cat", "egyptian cat"),
        "dog" to listOf("retriever", "terrier", "poodle", "beagle", "shepherd", "pug", "spaniel"),
        "apple" to listOf("granny smith", "apple"),
        "mouse" to listOf("mouse", "computer mouse")
    )
    return synonyms[target]?.any { label.contains(it) } == true
}
