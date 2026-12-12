package me.weishu.kernelsu.ui.screen.appearance

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class StickerPlacement(val left: Int, val top: Int, val side: Int)

internal fun statusStickerPlacement(
    width: Int,
    height: Int,
    baseSide: Float,
    x: Float,
    y: Float,
    scale: Float,
    rotation: Float,
): StickerPlacement {
    if (width <= 0 || height <= 0) return StickerPlacement(0, 0, 0)
    val radians = Math.toRadians(rotation.toDouble())
    val rotatedFactor = abs(cos(radians)) + abs(sin(radians))
    // Leave two pixels for integer placement around the rotated center.
    val maxSide = floor((minOf(width, height) - 2).coerceAtLeast(0) / rotatedFactor).toInt()
    val side = (baseSide * scale).roundToInt().coerceIn(0, maxSide)
    val overhang = ceil((side * (rotatedFactor - 1.0)) / 2).toInt()
    val left = (width * x - side / 2f).roundToInt().coerceIn(overhang, width - side - overhang)
    val top = (height * y - side / 2f).roundToInt().coerceIn(overhang, height - side - overhang)
    return StickerPlacement(left, top, side)
}
