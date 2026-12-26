package hx.cards.ui

import android.content.SharedPreferences
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import hx.cards.LibraryPalette

internal enum class Appearance { System, Light, Dark }

internal enum class GridDensity(val count: Int, val imageHeight: Int) {
    Compact(3, 110), Normal(2, 150), Large(1, 300);

    @Composable
    fun columns(): GridCells = if (LocalConfiguration.current.smallestScreenWidthDp < 600) {
        GridCells.Fixed(count)
    } else {
        GridCells.Adaptive(imageHeight.dp)
    }
}

internal const val DeviceDefault = -1
internal const val CustomColor = -2

internal data class LibrarySettings(
    val appearance: Appearance = Appearance.System,
    val color: Int = DeviceDefault,
    val customColor: Int = 0xBBDEFB,
    val density: GridDensity = GridDensity.Normal,
    val hideCardName: Boolean = false,
    val hideDeckName: Boolean = false,
    val fullscreenFirst: Boolean = false,
    val speedUpScanning: Boolean = false,
    val transparentNavigationBar: Boolean = false,
) {
    val rgb: Int? get() = when (color) {
        DeviceDefault -> null
        CustomColor -> customColor
        else -> color
    }

    fun save(preferences: SharedPreferences) {
        preferences.edit()
            .putString("appearance", appearance.name)
            .putInt("color", color)
            .putInt("customColor", customColor)
            .putString("density", density.name)
            .putBoolean("hideCardName", hideCardName)
            .putBoolean("hideDeckName", hideDeckName)
            .putBoolean("fullscreenFirst", fullscreenFirst)
            .putBoolean("speedUpScanning", speedUpScanning)
            .putBoolean("transparentNavigationBar", transparentNavigationBar)
            .apply()
    }

    companion object {
        fun load(preferences: SharedPreferences) = with(preferences) {
            val appearance = getString("appearance", null)
            val density = getString("density", null)
            LibrarySettings(
                appearance = Appearance.entries.find { it.name == appearance } ?: Appearance.System,
                color = getInt("color", DeviceDefault),
                customColor = getInt("customColor", 0xBBDEFB),
                density = GridDensity.entries.find { it.name == density } ?: GridDensity.Normal,
                hideCardName = getBoolean("hideCardName", false),
                hideDeckName = getBoolean("hideDeckName", false),
                fullscreenFirst = getBoolean("fullscreenFirst", false),
                speedUpScanning = getBoolean("speedUpScanning", false),
                transparentNavigationBar = getBoolean("transparentNavigationBar", false),
            )
        }
    }
}

internal val LocalLibrarySettings = compositionLocalOf { LibrarySettings() }

internal fun rgbColor(rgb: Int) = Color(0xFF000000.toInt() or rgb)

// Lift the device palette without replacing the system's hue choices.
private fun ColorScheme.brighterDarkScheme(): ColorScheme {
    fun Color.lift() = Color.White.copy(alpha = 0.06f).compositeOver(this)
    return copy(
        background = background.lift(),
        surface = surface.lift(),
        surfaceVariant = surfaceVariant.lift(),
        surfaceDim = surfaceDim.lift(),
        surfaceBright = surfaceBright.lift(),
        surfaceContainerLowest = surfaceContainerLowest.lift(),
        surfaceContainerLow = surfaceContainerLow.lift(),
        surfaceContainer = surfaceContainer.lift(),
        surfaceContainerHigh = surfaceContainerHigh.lift(),
        surfaceContainerHighest = surfaceContainerHighest.lift(),
        primary = primary.lift(),
        secondary = secondary.lift(),
    )
}

@Composable
internal fun CardsTheme(settings: LibrarySettings, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = when (settings.appearance) {
        Appearance.System -> isSystemInDarkTheme()
        Appearance.Light -> false
        Appearance.Dark -> true
    }
    val window = LocalActivity.current?.window
    LaunchedEffect(window, dark) {
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    val rgb = settings.rgb
    val colors = when {
        rgb != null -> remember(rgb, dark) {
            val base = if (dark) darkColorScheme() else lightColorScheme()
            val background = rgbColor(LibraryPalette.background(rgb, dark))
            val accent = rgbColor(LibraryPalette.accent(rgb, dark))
            val container = rgbColor(LibraryPalette.container(rgb, dark))
            val variant = lerp(background, base.onSurface, 0.08f)
            base.copy(
                background = background,
                surface = background,
                surfaceVariant = variant,
                surfaceDim = if (dark) background else variant,
                surfaceBright = if (dark) variant else container,
                surfaceContainerLowest = background,
                surfaceContainerLow = lerp(background, container, 0.5f),
                surfaceContainer = container,
                surfaceContainerHigh = lerp(container, base.onSurface, 0.04f),
                surfaceContainerHighest = lerp(container, base.onSurface, 0.08f),
                primary = accent,
                onPrimary = base.surface,
                surfaceTint = accent,
                primaryContainer = container,
                onPrimaryContainer = base.onSurface,
                secondary = accent,
                onSecondary = base.surface,
                secondaryContainer = lerp(background, accent, 0.18f),
                onSecondaryContainer = base.onSurface,
            )
        }
        dark -> {
            val base = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) dynamicDarkColorScheme(context)
                else darkColorScheme()
            base.brighterDarkScheme()
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> dynamicLightColorScheme(context)
        else -> lightColorScheme()
    }
    CompositionLocalProvider(LocalLibrarySettings provides settings) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}
