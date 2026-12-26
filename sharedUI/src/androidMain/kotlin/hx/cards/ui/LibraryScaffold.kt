package hx.cards.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.minus
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

// Draw only in the system navigation insets. The bar can sit on either side in landscape.
@Composable
internal fun Modifier.systemNavigationBarBackground(visible: Boolean = true): Modifier {
    val transparent = LocalLibrarySettings.current.transparentNavigationBar
    val alpha by animateFloatAsState(
        if (visible && !transparent) 1f else 0f,
        animationSpec = tween(180),
        label = "System navigation bar background",
    )
    val bars = WindowInsets.navigationBars
    // Android 7 only supports white navigation buttons.
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val color = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
        Color(0x801B1B1B).compositeOver(surface)
    } else surface
    return drawWithContent {
        drawContent()
        if (alpha == 0f) return@drawWithContent
        val left = bars.getLeft(this, layoutDirection).toFloat()
        val right = bars.getRight(this, layoutDirection).toFloat()
        val bottom = bars.getBottom(this).toFloat()
        if (bottom > 0) drawRect(color, Offset(0f, size.height - bottom), Size(size.width, bottom), alpha)
        if (left > 0) drawRect(color, Offset.Zero, Size(left, size.height), alpha)
        if (right > 0) drawRect(color, Offset(size.width - right, 0f), Size(right, size.height), alpha)
    }
}

@Composable
internal fun LibraryScaffold(
    itemCount: Int,
    topBar: @Composable () -> Unit,
    bottomBar: @Composable () -> Unit,
    floatingActionButton: @Composable () -> Unit,
    content: @Composable (listPadding: PaddingValues, onMenuVisibilityChange: (Boolean) -> Unit) -> Unit,
) {
    var visible by rememberSaveable(itemCount) { mutableStateOf(true) }
    var dimmed by remember { mutableStateOf(false) }
    val dimAlpha by animateFloatAsState(
        targetValue = if (dimmed) 0.38f else 0f,
        animationSpec = tween(200),
        label = "Tile menu backdrop",
    )
    val density = LocalDensity.current
    val scroll = remember(density, itemCount) {
        object : NestedScrollConnection {
            val hideDistance = with(density) { 12.dp.toPx() }
            val revealDistance = with(density) { AppBarHeight.toPx() }
            var distance = 0f

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // Count actual list movement. A pull at the top always restores the controls.
                distance = if (visible) (distance - consumed.y).coerceAtLeast(0f)
                    else (distance + consumed.y).coerceAtLeast(0f)
                if (available.y > 0f) {
                    visible = true
                    distance = 0f
                } else if (distance >= (if (visible) hideDistance else revealDistance)) {
                    visible = !visible
                    distance = 0f
                }
                return Offset.Zero
            }
        }
    }
    BackHandler(!visible) { visible = true }
    val insets = ScaffoldDefaults.contentWindowInsets
    Scaffold(
        contentWindowInsets = insets.only(WindowInsetsSides.Horizontal),
        modifier = Modifier.nestedScroll(scroll).drawWithContent {
            drawContent()
            // DropdownMenu has its own window above the entire scaffold.
            if (dimAlpha > 0f) drawRect(Color.Black.copy(alpha = dimAlpha))
        }.systemNavigationBarBackground(visible),
        topBar = {
            AnimatedVisibility(
                visible,
                enter = expandVertically(tween(180), expandFrom = Alignment.Bottom),
                exit = shrinkVertically(tween(180), shrinkTowards = Alignment.Bottom),
            ) { topBar() }
        },
        bottomBar = {
            AnimatedVisibility(
                visible,
                enter = expandVertically(tween(180), expandFrom = Alignment.Top),
                exit = shrinkVertically(tween(180), shrinkTowards = Alignment.Top),
            ) { bottomBar() }
        },
        floatingActionButton = {
            AnimatedVisibility(visible, enter = fadeIn(tween(180)), exit = fadeOut(tween(100))) {
                floatingActionButton()
            }
        },
    ) { padding ->
        // Scroll behind the island, but let the final row clear both it and the FAB.
        val islandHeight = padding.calculateBottomPadding()
        val viewport = if (itemCount == 0) padding else padding - PaddingValues(bottom = islandHeight)
        Box(Modifier.fillMaxSize().padding(viewport).consumeWindowInsets(padding)) {
            val clearance = if (visible) islandHeight + 72.dp else insets.asPaddingValues().calculateBottomPadding()
            content(PaddingValues(top = 8.dp, bottom = 8.dp + clearance)) { dimmed = it }
        }
    }
}
