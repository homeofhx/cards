package hx.cards.ui

import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.TorchState
import androidx.camera.core.UseCaseGroup
import androidx.camera.view.PreviewView
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min

private const val FRAME_INTERVAL_MILLIS = 100L
private val ScanGreen = Color(0xFF67E5AE)

private data class ScanPhoto(val bitmap: Bitmap, val corners: List<Offset>)

@Composable
fun CardScanner(onCancel: () -> Unit, onConfirm: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photo by remember { mutableStateOf<ScanPhoto?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            dismissOnBackPress = !saving,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val view = LocalView.current
        val transparentNavigationBar = LocalLibrarySettings.current.transparentNavigationBar
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            if (transparentNavigationBar) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                    @Suppress("DEPRECATION")
                    window.navigationBarColor = android.graphics.Color.TRANSPARENT
                }
            }
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
        MaterialTheme(colorScheme = darkColorScheme(primary = ScanGreen, onPrimary = Color.Black)) {
            Surface(Modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
                val captured = photo
                if (captured == null) {
                    LiveCardCamera(onCancel, { photo = it }, { error = it })
                } else {
                    CardCropReview(captured, saving, onCancel, { photo = null }) { corners ->
                        saving = true
                        scope.launch {
                            var savedPath: String? = null
                            try {
                                withContext(Dispatchers.IO) {
                                    savedPath = saveCardCrop(captured.bitmap, corners, File(context.filesDir, "card_images"))
                                }
                                onConfirm(checkNotNull(savedPath))
                            } catch (cancelled: CancellationException) {
                                savedPath?.let { File(it).delete() }
                                throw cancelled
                            } catch (_: Exception) {
                                error = "Couldn’t save the cropped photo. Try again."
                            } finally {
                                saving = false
                            }
                        }
                    }
                }
            }
            error?.let { message ->
                AlertDialog(
                    onDismissRequest = { error = null },
                    text = { Text(message) },
                    confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
                )
            }
        }
    }
}

@Composable
private fun LiveCardCamera(
    onCancel: () -> Unit,
    onPhoto: (ScanPhoto) -> Unit,
    onError: (String) -> Unit,
) {
    val context = LocalContext.current
    val holdMillis = if (LocalLibrarySettings.current.speedUpScanning) 200L else 500L
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val deliverPhoto by rememberUpdatedState(onPhoto)
    val showError by rememberUpdatedState(onError)
    val previewView = remember {
        PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
    }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var holdStartedAt by remember { mutableStateOf<Long?>(null) }
    var ready by remember { mutableStateOf(false) }
    var shutter by remember { mutableStateOf<(() -> Unit)?>(null) }
    var capturing by remember { mutableStateOf(false) }
    var toggleTorch by remember { mutableStateOf<(() -> Unit)?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var changingTorch by remember { mutableStateOf(false) }

    DisposableEffect(previewView, lifecycleOwner, viewportSize, holdMillis) {
        if (viewportSize == IntSize.Zero) return@DisposableEffect onDispose {}
        val guide = scanGuide(viewportSize.width.toFloat(), viewportSize.height.toFloat())
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val worker = Executors.newSingleThreadExecutor()
        val rotation = previewView.display?.rotation ?: android.view.Surface.ROTATION_0
        val preview = Preview.Builder().setTargetRotation(rotation).build()
        val analysis = ImageAnalysis.Builder().setTargetRotation(rotation)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        val capture = ImageCapture.Builder().setTargetRotation(rotation).build()
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        var torchCamera: Camera? = null
        var active = true
        var lastAnalyzed = 0L
        var lastDetection = 0L
        var anchor: List<Offset>? = null
        val streamObserver = Observer<PreviewView.StreamState> { state ->
            ready = state == PreviewView.StreamState.STREAMING
            if (!ready) {
                anchor = null
                holdStartedAt = null
            }
        }
        previewView.previewStreamState.observe(lifecycleOwner, streamObserver)
        val torchObserver = Observer<Int> { state -> torchOn = state == TorchState.ON }

        fun takePhoto() {
            if (!active || !ready || capturing || changingTorch) return
            capturing = true
            holdStartedAt = null
            val previousCorners = anchor
            anchor = null
            capture.takePicture(mainExecutor, object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    if (!active) {
                        image.close()
                        return
                    }
                    val sensorRotation = capture.resolutionInfo?.rotationDegrees ?: image.imageInfo.rotationDegrees
                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        val result = try {
                            withContext(Dispatchers.Default) {
                                val viewportAspect = viewportSize.width.toFloat() / viewportSize.height
                                val bitmap = image.uprightBitmap(viewportAspect, sensorRotation)
                                val corners = findCardEdges(bitmap, guide) ?: previousCorners ?: guide.corners()
                                ScanPhoto(bitmap, corners)
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            Log.w("CardScanner", "Unable to prepare the captured photo", error)
                            null
                        } finally {
                            image.close()
                        }
                        if (active) {
                            capturing = false
                            if (result != null) deliverPhoto(result) else showError("Couldn’t open the photo. Try again.")
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    if (active) {
                        capturing = false
                        showError("Couldn’t take a photo. Try again.")
                    }
                }
            })
        }

        fun changeTorch(camera: Camera) {
            if (!active || !ready || capturing || changingTorch) return
            changingTorch = true
            anchor = null
            holdStartedAt = null
            val request = camera.cameraControl.enableTorch(!torchOn)
            request.addListener({
                if (active) {
                    changingTorch = false
                    try {
                        request.get()
                    } catch (_: Exception) {
                        if (ready) showError("Couldn’t change the flashlight. Try again.")
                    }
                }
            }, mainExecutor)
        }

        analysis.setAnalyzer(worker) { frame ->
            val now = SystemClock.elapsedRealtime()
            if (now - lastAnalyzed < FRAME_INTERVAL_MILLIS) {
                frame.close()
                return@setAnalyzer
            }
            lastAnalyzed = now
            val corners = try {
                findCardEdges(frame, guide)
            } catch (_: IndexOutOfBoundsException) {
                null
            } finally {
                frame.close()
            }
            mainExecutor.execute {
                if (!active || !ready || capturing || changingTorch) return@execute
                if (corners == null || SystemClock.elapsedRealtime() - now > 350) {
                    anchor = null
                    holdStartedAt = null
                    return@execute
                }
                val initial = anchor
                val startedAt = holdStartedAt
                val steadySince = if (startedAt == null || initial == null || now - lastDetection > 350 ||
                    initial.indices.any { index ->
                        val delta = initial[index] - corners[index]
                        kotlin.math.abs(delta.x) > guide.width * 0.035f ||
                            kotlin.math.abs(delta.y) > guide.height * 0.035f
                    }
                ) {
                    anchor = corners
                    now
                } else {
                    startedAt
                }
                holdStartedAt = steadySince
                lastDetection = now
                if (now - steadySince >= holdMillis) takePhoto()
            }
        }
        providerFuture.addListener({
            if (active) {
                try {
                    val cameraProvider = providerFuture.get()
                    provider = cameraProvider
                    preview.surfaceProvider = previewView.surfaceProvider
                    val group = UseCaseGroup.Builder()
                        .setViewPort(checkNotNull(previewView.viewPort))
                        .addUseCase(preview)
                        .addUseCase(analysis)
                        .addUseCase(capture)
                        .build()
                    val camera = cameraProvider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, group)
                    if (camera.cameraInfo.hasFlashUnit()) {
                        torchCamera = camera
                        camera.cameraInfo.torchState.observe(lifecycleOwner, torchObserver)
                        toggleTorch = { changeTorch(camera) }
                    }
                    shutter = ::takePhoto
                } catch (_: Exception) {
                    showError("The rear camera is unavailable.")
                }
            }
        }, mainExecutor)
        onDispose {
            active = false
            shutter = null
            toggleTorch = null
            torchOn = false
            changingTorch = false
            ready = false
            capturing = false
            holdStartedAt = null
            previewView.previewStreamState.removeObserver(streamObserver)
            torchCamera?.apply {
                cameraInfo.torchState.removeObserver(torchObserver)
                cameraControl.enableTorch(false)
            }
            analysis.clearAnalyzer()
            provider?.unbind(preview, analysis, capture)
            worker.shutdown()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().onSizeChanged { viewportSize = it }) {
        val guide = scanGuide(maxWidth.value, maxHeight.value)
        val showCaptureProgress = holdStartedAt != null || capturing
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            val corners = guide.corners().map { it.inSize(size) }
            drawMask(corners)
            drawPath(polygon(corners), if (showCaptureProgress) ScanGreen else Color.White, style = Stroke(2.dp.toPx()))
        }
        Box(
            modifier = Modifier.fillMaxWidth().height(maxHeight * guide.top)
                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            CaptureHint(holdStartedAt, capturing, holdMillis)
        }
        Box(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp)) {
            val canCapture = ready && !capturing && !changingTorch
            TextButton(
                onClick = onCancel,
                modifier = Modifier.align(Alignment.TopStart),
            ) { Text("Cancel", color = Color.White) }

            TextButton(
                onClick = { toggleTorch?.invoke() },
                enabled = canCapture && toggleTorch != null,
                modifier = Modifier.align(Alignment.TopEnd),
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
            ) { Text(if (torchOn) "Close Flashlight" else "Open Flashlight") }

            Button(
                onClick = { shutter?.invoke() },
                enabled = canCapture,
                modifier = Modifier.align(
                    if (viewportSize.width > viewportSize.height) Alignment.CenterEnd else Alignment.BottomCenter,
                ).size(76.dp)
                    .border(3.dp, Color.White, CircleShape).padding(7.dp)
                    .semantics { contentDescription = "Take photo" },
                shape = CircleShape,
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White),
            ) {}
        }
    }
}

@Composable
private fun CaptureHint(holdStartedAt: Long?, capturing: Boolean, holdMillis: Long) {
    val fill = remember(holdStartedAt) { Animatable(0f) }
    LaunchedEffect(holdStartedAt, holdMillis) {
        if (holdStartedAt != null) {
            val elapsed = (SystemClock.elapsedRealtime() - holdStartedAt).coerceIn(0L, holdMillis)
            fill.snapTo(elapsed.toFloat() / holdMillis)
            fill.animateTo(1f, tween((holdMillis - elapsed).toInt(), easing = LinearEasing))
        }
    }
    val progress = when {
        capturing -> 1f
        holdStartedAt != null -> fill.value
        else -> null
    }
    val status = if (progress == null) "Position the card into the capture area" else "Capturing... Hold tight"
    val progressAccessibility = if (progress == null) Modifier else Modifier.progressSemantics(progress)
    Box(
        modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .drawBehind {
                if (progress != null) {
                    drawRect(ScanGreen.copy(alpha = 0.36f), size = Size(size.width * progress, size.height))
                }
            }
            .then(progressAccessibility),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            status,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            color = Color.White,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun CardCropReview(
    photo: ScanPhoto,
    saving: Boolean,
    onCancel: () -> Unit,
    onRetake: () -> Unit,
    onConfirm: (List<Offset>) -> Unit,
) {
    var corners by remember(photo) { mutableStateOf(photo.corners) }
    val image = remember(photo) { photo.bitmap.asImageBitmap() }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp)) {
        Text("Drag the corners to fit the card", Modifier.align(Alignment.CenterHorizontally))
        Canvas(
            Modifier.fillMaxWidth().weight(1f).pointerInput(photo, saving) {
                if (saving) return@pointerInput
                var corner: Int? = null
                var grabOffset = Offset.Zero
                val margin = 16.dp.toPx()
                detectDragGestures(
                    onDragStart = { position ->
                        val frame = fitImage(Size(size.width.toFloat(), size.height.toFloat()), photo.bitmap, margin)
                        val nearest = corners.indices.minBy { (frame.project(corners[it]) - position).getDistance() }
                        val handle = frame.project(corners[nearest])
                        corner = nearest.takeIf { (handle - position).getDistance() <= 36.dp.toPx() }
                        grabOffset = handle - position
                    },
                    onDragEnd = { corner = null },
                    onDragCancel = { corner = null },
                ) { change, _ ->
                    val index = corner ?: return@detectDragGestures
                    change.consume()
                    val frame = fitImage(Size(size.width.toFloat(), size.height.toFloat()), photo.bitmap, margin)
                    val position = change.position + grabOffset
                    val point = Offset(
                        ((position.x - frame.left) / frame.width).coerceIn(0f, 1f),
                        ((position.y - frame.top) / frame.height).coerceIn(0f, 1f),
                    )
                    val adjusted = corners.toMutableList().apply { this[index] = point }
                    if (adjusted.isCropQuad()) corners = adjusted
                }
            },
        ) {
            val frame = fitImage(size, photo.bitmap, 16.dp.toPx())
            drawImage(
                image,
                dstOffset = IntOffset(frame.left.toInt(), frame.top.toInt()),
                dstSize = IntSize(frame.width.toInt(), frame.height.toInt()),
            )
            val handles = corners.map(frame::project)
            drawMask(handles)
            drawPath(polygon(handles), ScanGreen, style = Stroke(2.dp.toPx()))
            handles.forEach { handle ->
                drawCircle(Color.Black, 10.dp.toPx(), handle)
                drawCircle(ScanGreen, 8.dp.toPx(), handle)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCancel, enabled = !saving) { Text("Cancel") }
            TextButton(onClick = onRetake, enabled = !saving) { Text("Retake") }
            Button(onClick = { onConfirm(corners) }, enabled = !saving) { Text("Confirm") }
        }
    }
}

private fun scanGuide(width: Float, height: Float): Rect {
    if (width <= 0f || height <= 0f) return Rect.Zero
    val side = min(width * 0.84f, height * 0.60f)
    val x = side / width / 2f
    val y = side / height / 2f
    return Rect(0.5f - x, 0.5f - y, 0.5f + x, 0.5f + y)
}

private fun fitImage(size: Size, bitmap: Bitmap, margin: Float): Rect {
    val scale = min(
        (size.width - margin * 2).coerceAtLeast(1f) / bitmap.width,
        (size.height - margin * 2).coerceAtLeast(1f) / bitmap.height,
    )
    val width = bitmap.width * scale
    val height = bitmap.height * scale
    val left = (size.width - width) / 2
    val top = (size.height - height) / 2
    return Rect(left, top, left + width, top + height)
}

private fun Offset.inSize(size: Size) = Offset(x * size.width, y * size.height)

private fun Rect.project(point: Offset) = topLeft + point.inSize(size)

private fun polygon(points: List<Offset>) = Path().apply {
    moveTo(points.first().x, points.first().y)
    points.drop(1).forEach { lineTo(it.x, it.y) }
    close()
}

private fun DrawScope.drawMask(corners: List<Offset>) {
    val mask = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(Rect(Offset.Zero, size))
        addPath(polygon(corners))
    }
    drawPath(mask, Color.Black.copy(alpha = 0.62f))
}
