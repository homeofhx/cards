package hx.cards.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect as PixelRect
import androidx.camera.core.ImageProxy
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val SAMPLE_SIZE = 176

internal fun Rect.corners(): List<Offset> = listOf(topLeft, topRight, bottomRight, bottomLeft)

internal fun List<Offset>.isCropQuad(): Boolean = size == 4 && indices.all { index ->
    val first = this[(index + 1) % size] - this[index]
    val second = this[(index + 2) % size] - this[(index + 1) % size]
    first.x * second.y - first.y * second.x > 0.0004f
}

internal fun findCardEdges(image: ImageProxy, guide: Rect): List<Offset>? {
    val crop = image.cropRect
    val plane = image.planes[0]
    val buffer = plane.buffer
    val start = buffer.position()
    val rotation = image.imageInfo.rotationDegrees
    return findEdges(guide) { x, y ->
        val sourceX = when (rotation) {
            90 -> y
            180 -> 1f - x
            270 -> 1f - y
            else -> x
        }
        val sourceY = when (rotation) {
            90 -> 1f - x
            180 -> 1f - y
            270 -> x
            else -> y
        }
        val column = crop.left + (sourceX * (crop.width() - 1)).roundToInt()
        val row = crop.top + (sourceY * (crop.height() - 1)).roundToInt()
        buffer.get(start + row * plane.rowStride + column * plane.pixelStride).toInt() and 0xff
    }
}

internal fun findCardEdges(bitmap: Bitmap, guide: Rect): List<Offset>? = findEdges(guide) { x, y ->
    val pixel = bitmap.getPixel((x * (bitmap.width - 1)).roundToInt(), (y * (bitmap.height - 1)).roundToInt())
    ((pixel shr 16 and 0xff) * 77 + (pixel shr 8 and 0xff) * 150 + (pixel and 0xff) * 29) shr 8
}

private inline fun findEdges(guide: Rect, luma: (Float, Float) -> Int): List<Offset>? {
    val left = (guide.left - guide.width * 0.10f).coerceAtLeast(0f)
    val top = (guide.top - guide.height * 0.10f).coerceAtLeast(0f)
    val right = (guide.right + guide.width * 0.10f).coerceAtMost(1f)
    val bottom = (guide.bottom + guide.height * 0.10f).coerceAtMost(1f)
    val pixels = IntArray(SAMPLE_SIZE * SAMPLE_SIZE) { index ->
        val x = left + (right - left) * (index % SAMPLE_SIZE) / (SAMPLE_SIZE - 1)
        val y = top + (bottom - top) * (index / SAMPLE_SIZE) / (SAMPLE_SIZE - 1)
        luma(x, y)
    }

    val topEdge = findEdge(pixels, horizontal = true, leading = true) ?: return null
    val bottomEdge = findEdge(pixels, horizontal = true, leading = false) ?: return null
    val leftEdge = findEdge(pixels, horizontal = false, leading = true) ?: return null
    val rightEdge = findEdge(pixels, horizontal = false, leading = false) ?: return null
    val corners = listOf(
        topEdge.intersection(leftEdge),
        topEdge.intersection(rightEdge),
        bottomEdge.intersection(rightEdge),
        bottomEdge.intersection(leftEdge),
    ).map { point ->
        Offset(
            left + point.x * (right - left) / (SAMPLE_SIZE - 1),
            top + point.y * (bottom - top) / (SAMPLE_SIZE - 1),
        )
    }
    val (topLeft, topRight, bottomRight, bottomLeft) = corners
    val width = (topRight.x - topLeft.x + bottomRight.x - bottomLeft.x) / (2 * guide.width)
    val height = (bottomLeft.y - topLeft.y + bottomRight.y - topRight.y) / (2 * guide.height)
    val aspect = min(width, height) / max(width, height)
    val toleranceX = guide.width * 0.035f
    val toleranceY = guide.height * 0.035f
    return corners.takeIf {
        min(width, height) >= 0.44f && aspect in 0.45f..0.85f && it.isCropQuad() && it.all { corner ->
            corner.x in (guide.left - toleranceX)..(guide.right + toleranceX) &&
                corner.y in (guide.top - toleranceY)..(guide.bottom + toleranceY)
        }
    }
}

private data class Edge(val slope: Float, val intercept: Float) {
    // Horizontal lines are y = mx + b. Vertical lines are x = my + b.
    fun intersection(vertical: Edge): Offset {
        val x = (vertical.intercept + vertical.slope * intercept) / (1 - vertical.slope * slope)
        return Offset(x, slope * x + intercept)
    }
}

private fun findEdge(pixels: IntArray, horizontal: Boolean, leading: Boolean): Edge? {
    val along = if (horizontal) 1 else SAMPLE_SIZE
    val across = if (horizontal) SAMPLE_SIZE else 1
    val center = (SAMPLE_SIZE - 1) / 2f
    val samplePositions = SAMPLE_SIZE / 4..SAMPLE_SIZE * 3 / 4 step 2
    val gradients = IntArray(pixels.size)
    for (position in samplePositions) {
        for (normal in 2 until SAMPLE_SIZE - 2) {
            val index = position * along + normal * across
            val cross = pixels[index + 2 * across] - pixels[index - 2 * across]
            val tangent = pixels[index + 2 * along] - pixels[index - 2 * along]
            if (abs(cross) >= 14 && abs(cross) >= abs(tangent)) {
                gradients[position * SAMPLE_SIZE + normal] = cross.coerceIn(-80, 80)
            }
        }
    }

    val band = if (leading) {
        SAMPLE_SIZE * 6 / 100..SAMPLE_SIZE * 37 / 100
    } else {
        SAMPLE_SIZE * 63 / 100..SAMPLE_SIZE * 94 / 100
    }
    val minimumHits = samplePositions.count() * 2 / 3
    var best: Edge? = null
    var bestScore = 0
    for (midpoint in band) {
        for (step in -10..10) {
            val slope = step * 0.045f
            var positive = 0
            var negative = 0
            var positiveHits = 0
            var negativeHits = 0
            for (position in samplePositions) {
                val normal = (midpoint + slope * (position - center)).roundToInt()
                if (normal !in 2 until SAMPLE_SIZE - 2) continue
                val index = position * SAMPLE_SIZE + normal
                val previous = gradients[index - 1]
                val current = gradients[index]
                val next = gradients[index + 1]
                val positiveGradient = maxOf(previous, current, next)
                val negativeGradient = -minOf(previous, current, next)
                if (positiveGradient > 0) {
                    positive += positiveGradient
                    positiveHits++
                }
                if (negativeGradient > 0) {
                    negative += negativeGradient
                    negativeHits++
                }
            }
            // A card boundary should continue along most of the side with the same polarity.
            val score = max(
                if (positiveHits >= minimumHits) positive else 0,
                if (negativeHits >= minimumHits) negative else 0,
            )
            if (score > bestScore) {
                bestScore = score
                best = Edge(slope, midpoint - slope * center)
            }
        }
    }
    return best
}

internal fun ImageProxy.uprightBitmap(viewportAspect: Float, sensorRotation: Int): Bitmap {
    val bitmap = toBitmap()
    val reportedCrop = cropRect
    var degrees = imageInfo.rotationDegrees
    val crop = if (bitmap.width == width && bitmap.height == height &&
        reportedCrop.left >= 0 && reportedCrop.top >= 0 &&
        reportedCrop.right <= bitmap.width && reportedCrop.bottom <= bitmap.height && !reportedCrop.isEmpty
    ) {
        reportedCrop
    } else {
        // Some camera drivers report a rotated JPEG while returning unrotated pixels, or vice versa.
        val axesSwapped = (bitmap.width > bitmap.height) != (width > height)
        if (axesSwapped) degrees = if (degrees % 180 == 0) sensorRotation else 0
        val aspect = if (degrees % 180 == 0) viewportAspect else 1f / viewportAspect
        val cropWidth = (bitmap.height * aspect).roundToInt().coerceIn(1, bitmap.width)
        val cropHeight = (bitmap.width / aspect).roundToInt().coerceIn(1, bitmap.height)
        val left = (bitmap.width - cropWidth) / 2
        val top = (bitmap.height - cropHeight) / 2
        PixelRect(left, top, left + cropWidth, top + cropHeight)
    }
    val rotation = Matrix().apply { postRotate(degrees.toFloat()) }
    return Bitmap.createBitmap(bitmap, crop.left, crop.top, crop.width(), crop.height(), rotation, true)
        .also { if (it !== bitmap) bitmap.recycle() }
}

internal fun saveCardCrop(bitmap: Bitmap, corners: List<Offset>, directory: File): String {
    require(corners.isCropQuad())
    val points = corners.map { Offset(it.x * (bitmap.width - 1), it.y * (bitmap.height - 1)) }
    val (topLeft, topRight, bottomRight, bottomLeft) = points
    val width = max((topRight - topLeft).getDistance(), (bottomRight - bottomLeft).getDistance()).roundToInt()
    val height = max((bottomLeft - topLeft).getDistance(), (bottomRight - topRight).getDistance()).roundToInt()
    require(width > 1 && height > 1)
    val source = points.flatMap { listOf(it.x, it.y) }.toFloatArray()
    val target = floatArrayOf(0f, 0f, width.toFloat(), 0f, width.toFloat(), height.toFloat(), 0f, height.toFloat())
    val transform = Matrix()
    check(transform.setPolyToPoly(source, 0, target, 0, points.size))

    val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    try {
        android.graphics.Canvas(result).drawBitmap(bitmap, transform, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
        directory.mkdirs()
        val file = File.createTempFile("card_", ".jpg", directory)
        try {
            file.outputStream().use { check(result.compress(Bitmap.CompressFormat.JPEG, 92, it)) }
        } catch (error: Exception) {
            file.delete()
            throw error
        }
        return file.absolutePath
    } finally {
        result.recycle()
    }
}
