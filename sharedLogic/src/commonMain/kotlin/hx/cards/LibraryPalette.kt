package hx.cards

import kotlin.math.pow
import kotlin.math.roundToInt

/** Opaque sRGB colors shared by the native settings pickers and library themes. */
object LibraryPalette {
    val presets = listOf(
        0xFFCDD2, 0xF8BBD0, 0xE1BEE7, 0xD1C4E9, 0xC5CAE9,
        0xBBDEFB, 0xB3E5FC, 0xB2EBF2, 0xB2DFDB, 0xC8E6C9,
        0xDCEDC8, 0xF0F4C3, 0xFFF9C4, 0xFFECB3, 0xFFE0B2,
        0xFFCCBC, 0xD7CCC8, 0xF5F5F5, 0xCFD8DC, 0xFFFFFF,
    )

    // Keep the light presets intact. Bring custom colors into the same readable
    // range before deriving the darker background and raised surfaces.
    fun background(rgb: Int, dark: Boolean): Int {
        if (dark) return mix(rgb, 0, 0.76)
        for (step in 0..16) {
            val tint = mix(rgb, 255, step / 20.0)
            if (luminance(tint) >= 0.56) return tint
        }
        return 0xFFFFFF
    }

    fun accent(rgb: Int, dark: Boolean): Int = if (dark) {
        mix(rgb, 255, if (luminance(rgb) >= 0.48) 0.16 else 0.8)
    } else {
        if (luminance(rgb) <= 0.08) rgb else mix(rgb, 0, 0.68)
    }

    fun container(rgb: Int, dark: Boolean): Int {
        val page = background(rgb, dark)
        return when {
            dark -> mix(page, 255, 0.09)
            luminance(page) > 0.9 -> mix(page, 0, 0.05)
            else -> mix(page, 255, 0.58)
        }
    }

    fun prefersDarkText(rgb: Int) = luminance(rgb) > 0.179

    private fun luminance(rgb: Int): Double {
        fun linear(shift: Int): Double {
            val value = (rgb shr shift and 255) / 255.0
            return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(16) + 0.7152 * linear(8) + 0.0722 * linear(0)
    }

    private fun mix(rgb: Int, gray: Int, fraction: Double): Int {
        fun channel(shift: Int) = ((rgb shr shift and 255) * (1 - fraction) + gray * fraction).roundToInt()
        return (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }
}
