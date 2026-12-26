package hx.cards.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.zIndex
import kotlin.math.hypot

private const val IrisDuration = 340
private const val EditorFadeDuration = 180
private val reverseIrisEasing = Easing { 1f - FastOutSlowInEasing.transform(1f - it) }

internal class LibraryAddMotion {
    var origin = TransformOrigin.Center
    var buttonRadius = 0f
    var addedId by mutableStateOf<Long?>(null)
}

@Composable
internal fun LibraryAddButton(motion: LibraryAddMotion, label: String, onClick: () -> Unit) {
    FloatingActionButton(
        onClick = onClick,
        modifier = Modifier.onGloballyPositioned { button ->
            val bounds = button.boundsInRoot()
            val center = bounds.center
            motion.buttonRadius = bounds.minDimension / 2f
            val root = button.findRootCoordinates().size
            motion.origin = TransformOrigin(center.x / root.width, center.y / root.height)
        },
    ) {
        Icon(Icons.Default.Add, contentDescription = label)
    }
}

@Composable
internal fun AnimatedVisibilityScope.AddEditorIris(motion: LibraryAddMotion?, content: @Composable () -> Unit) {
    if (motion == null) {
        content()
        return
    }

    val color = FloatingActionButtonDefaults.containerColor
    // A saved item has its own flight into the grid. Only Back closes the iris.
    val returning = transition.targetState == EnterExitState.PostExit && motion.addedId == null
    fun progress(state: EnterExitState) = when (state) {
        EnterExitState.PreEnter -> 0f
        EnterExitState.Visible -> 1f
        EnterExitState.PostExit -> if (motion.addedId == null) 0f else 1f
    }

    val spread by transition.animateFloat(
        transitionSpec = {
            if (returning) tween(IrisDuration, delayMillis = EditorFadeDuration, easing = reverseIrisEasing)
            else tween(IrisDuration, easing = FastOutSlowInEasing)
        },
        label = "Add iris radius",
    ) { progress(it) }
    val editorAlpha by transition.animateFloat(
        transitionSpec = { tween(EditorFadeDuration, delayMillis = if (returning) 0 else IrisDuration + 40) },
        label = "Add editor fade",
    ) { progress(it) }

    Box(Modifier.fillMaxSize().drawWithContent {
        if (spread < 1f) {
            val center = Offset(size.width * motion.origin.pivotFractionX, size.height * motion.origin.pivotFractionY)
            val radius = hypot(maxOf(center.x, size.width - center.x), maxOf(center.y, size.height - center.y))
            drawCircle(color, motion.buttonRadius + (radius - motion.buttonRadius) * spread, center)
        } else {
            drawContent()
            if (editorAlpha < 1f) drawRect(color, alpha = 1f - editorAlpha)
        }
    }) {
        content()
        if (returning || transition.currentState == EnterExitState.PreEnter) {
            // Block taps on the form while it is still hidden behind the iris.
            Box(Modifier.matchParentSize().pointerInput(Unit) {})
        }
    }
}

// Animate the tile itself, keeping its sorted slot reserved during the flight.
@Composable
internal fun Modifier.arrivingTile(id: Long, motion: LibraryAddMotion?): Modifier {
    if (motion?.addedId != id) return this
    val progress = remember(id) { Animatable(0f) }
    var distance by remember(id) { mutableStateOf(Offset.Unspecified) }
    if (distance.isSpecified) {
        LaunchedEffect(id) {
            try {
                progress.animateTo(1f, tween(430, delayMillis = 140))
            } finally {
                // Don't repeat the flight if the user scrolls this tile away mid-animation.
                if (motion.addedId == id) motion.addedId = null
            }
        }
    }
    return zIndex(1f).onGloballyPositioned { tile ->
        val root = tile.findRootCoordinates().size
        val origin = Offset(root.width * motion.origin.pivotFractionX, root.height * motion.origin.pivotFractionY)
        val center = tile.positionInRoot() + Offset(tile.size.width / 2f, tile.size.height / 2f)
        distance = origin - center
    }.graphicsLayer {
        val fraction = progress.value
        alpha = (fraction * 4f).coerceAtMost(1f)
        scaleX = 0.25f + 0.75f * fraction
        scaleY = scaleX
        if (distance.isSpecified) {
            translationX = distance.x * (1f - fraction)
            translationY = distance.y * (1f - fraction)
        }
    }
}
