package hx.cards.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateZoomBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private data class LibraryImageScope(
    val shared: SharedTransitionScope,
    val visibility: AnimatedVisibilityScope,
)

private val LocalLibraryImageScope = staticCompositionLocalOf<LibraryImageScope?> { null }

@Composable
internal fun LibraryImageTransitions(
    shared: SharedTransitionScope,
    visibility: AnimatedVisibilityScope,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalLibraryImageScope provides LibraryImageScope(shared, visibility), content = content)
}

@Composable
internal fun Modifier.cardImageTransition(cardId: Long) = libraryImageTransition("card-image-$cardId")

@Composable
internal fun Modifier.deckCoverTransition(deckId: Long) = libraryImageTransition("deck-cover-$deckId")

@Composable
private fun Modifier.libraryImageTransition(key: String): Modifier {
    val scope = LocalLibraryImageScope.current ?: return this
    return with(scope.shared) {
        sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = scope.visibility,
            boundsTransform = { _, _ -> tween(320, easing = FastOutSlowInEasing) },
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            enter = fadeIn(tween(175, delayMillis = 35)),
            exit = fadeOut(tween(175, delayMillis = 100)),
        )
    }
}

@Composable
internal fun CardImageViewer(
    cardId: Long,
    name: String,
    path: String,
    onClose: () -> Unit,
    onShowDetails: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val window = LocalActivity.current?.window
    if (window != null) {
        LifecycleResumeEffect(window) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            val behavior = controller.systemBarsBehavior
            val lightStatus = controller.isAppearanceLightStatusBars
            val lightNavigation = controller.isAppearanceLightNavigationBars
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            onPauseOrDispose {
                controller.systemBarsBehavior = behavior
                controller.isAppearanceLightStatusBars = lightStatus
                controller.isAppearanceLightNavigationBars = lightNavigation
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val image = remember(context, path) {
        ImageRequest.Builder(context).data(File(path)).size(coil3.size.Size.ORIGINAL).build()
    }
    val coroutineScope = rememberCoroutineScope()
    var viewport by remember { mutableStateOf(Size.Zero) }
    var photoSize by remember { mutableStateOf(Size.Zero) }
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var closing by remember { mutableStateOf(false) }
    val showDetails by rememberUpdatedState(onShowDetails)

    val transform = rememberTransformableState { centroid, zoom, pan, _ ->
        val nextScale = (scale * zoom).coerceIn(1f, 5f)
        val focalPoint = if (centroid.isSpecified) centroid - viewport.center else Offset.Zero
        val nextOffset = (offset - focalPoint) * (nextScale / scale) + focalPoint + pan
        val fit = if (photoSize.isEmpty() || viewport.isEmpty()) {
            Size.Zero
        } else {
            val factor = minOf(viewport.width / photoSize.width, viewport.height / photoSize.height)
            Size(photoSize.width * factor, photoSize.height * factor)
        }
        val maxX = ((fit.width * nextScale - viewport.width) / 2).coerceAtLeast(0f)
        val maxY = ((fit.height * nextScale - viewport.height) / 2).coerceAtLeast(0f)
        offset = Offset(nextOffset.x.coerceIn(-maxX, maxX), nextOffset.y.coerceIn(-maxY, maxY))
        scale = nextScale
    }

    fun toggleZoom(at: Offset = Offset.Unspecified) {
        if (closing) return
        coroutineScope.launch {
            val target = if (scale > 1.01f) 1f else 2.5f
            transform.animateZoomBy(target / scale, tween(220), centroid = at)
        }
    }

    fun leave(destination: () -> Unit) {
        if (closing) return
        closing = true
        coroutineScope.launch {
            try {
                if (scale > 1f) transform.animateZoomBy(1f / scale, tween(140))
            } finally {
                if (isActive) destination()
            }
        }
    }

    fun close() = leave(onClose)

    BackHandler(onBack = ::close)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Box(
            Modifier.fillMaxSize()
                .onSizeChanged { size ->
                    viewport = size.toSize()
                    scale = 1f
                    offset = Offset.Zero
                }
                .clipToBounds()
                .transformable(transform, canPan = { scale > 1f }, enabled = !closing)
                .pointerInput(transform) {
                    detectTapGestures(
                        onDoubleTap = { toggleZoom(it) },
                        onTap = { close() },
                    )
                }
                .pointerInput(onShowDetails != null) {
                    val threshold = 64.dp.toPx()
                    if (showDetails == null) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (scale > 1f || closing) return@awaitEachGesture
                        var dragging = false
                        while (true) {
                            // Leave multi-touch and zoomed panning to transformable.
                            val change = awaitPointerEvent().changes.singleOrNull() ?: break
                            if (change.isConsumed || change.id != down.id || scale > 1f) break
                            val delta = change.position - down.position
                            if (!change.pressed) {
                                if (dragging && -delta.y >= threshold && -delta.y > abs(delta.x)) {
                                    showDetails?.let(::leave)
                                }
                                break
                            }
                            if (delta.getDistance() > viewConfiguration.touchSlop) dragging = true
                            if (dragging) change.consume()
                        }
                    }
                }
                .semantics {
                    customActions = buildList {
                        add(CustomAccessibilityAction("Toggle zoom") {
                            toggleZoom()
                            true
                        })
                        showDetails?.let { details ->
                            add(CustomAccessibilityAction("Show card details") {
                                leave(details)
                                true
                            })
                        }
                    }
                },
        ) {
            AsyncImage(
                model = image,
                contentDescription = name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().cardImageTransition(cardId).graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
                onSuccess = { state ->
                    val loaded = state.result.image
                    photoSize = Size(loaded.width.toFloat(), loaded.height.toFloat())
                },
            )
        }
        IconButton(
            onClick = ::close,
            modifier = Modifier.align(Alignment.TopStart).windowInsetsPadding(WindowInsets.safeDrawing),
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = Color.Black.copy(alpha = 0.65f),
                contentColor = Color.White,
            ),
        ) {
            Icon(Icons.Default.Close, contentDescription = "Close full-screen image")
        }
    }
}
