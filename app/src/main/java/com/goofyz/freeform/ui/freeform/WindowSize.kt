package com.goofyz.freeform.ui.freeform

import kotlin.math.abs
import kotlin.math.roundToInt

internal data class WindowSize(val width: Int, val height: Int) {
    companion object {
        fun resize(w: Int, h: Int, maxW: Int, maxH: Int, dx: Float, dy: Float, free: Boolean): WindowSize {
            val ratio = w.toFloat() / h
            if (free) {
                val height = (h + dy).roundToInt().coerceIn(minOf(480, maxH), maxH)
                // Avoid extreme virtual display ratios and oversized buffers.
                val limit = minOf(maxW, height)
                val width = (w + dx).roundToInt().coerceIn(minOf(limit, maxOf(280, height / 4)), limit)
                return WindowSize(width, height)
            }
            val limit = minOf(maxH, (maxW / ratio).toInt()).coerceAtLeast(1)
            val delta = if (abs(dx) > abs(dy)) dx / ratio else dy
            val height = (h + delta).roundToInt().coerceIn(minOf(480, limit), limit)
            return WindowSize((height * ratio).roundToInt().coerceIn(1, maxW), height)
        }
    }
}
