package com.moonbench.bifrost.animations

import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

/** Steps per unit of time, relative to the effect's original update rate. */
class StepResolution private constructor(val percent: Int) {
    companion object {
        const val KEY = "stepResolutionPercent"
        // Include the 10% minimum alongside the 25% stops so 100% stays selectable.
        val options = (listOf(10) + (25..500 step 25)).map(::StepResolution)
        val DEFAULT = options.first { it.percent == 100 }

        fun fromPercent(percent: Int) = options.firstOrNull { it.percent == percent } ?: DEFAULT
        fun fromJson(obj: JSONObject) = fromPercent(obj.optInt(KEY, DEFAULT.percent))
    }

    val scale = 100.0 / percent

    /** Preserve exponential fades and event probabilities over the same elapsed time. */
    fun blend(fraction: Float): Float =
        if (scale == 1.0) fraction else (1.0 - (1.0 - fraction).pow(scale)).toFloat()

    internal fun interpolateChannel(from: Int, to: Int, factor: Float): Int {
        if (from == to) return from.coerceIn(0, 255)
        val f = factor.coerceIn(0f, 1f)
        val raw = from + (to - from) * f
        val result = if (abs(to - raw) < 1f) to else raw.roundToInt()
        // Repeated blends at high resolution can otherwise round back to the same
        // integer forever, even several RGB or brightness units from the target.
        if (scale < 1.0 && f > 0f && result == from) {
            return (from + to.compareTo(from)).coerceIn(0, 255)
        }
        return result.coerceIn(0, 255)
    }
}

/** Carry fractional milliseconds between frames on a single animation's render thread.
 *  For example, a 16 ms tick at 500% takes five updates of 3, 3, 3, 3 and 4 ms. */
internal class StepClock {
    private var previousPercent = 0
    private var remainder = 0L

    fun nextDelayMs(baseMs: Long, resolution: StepResolution): Long {
        val percent = resolution.percent
        if (previousPercent != percent) {
            previousPercent = percent
            remainder = 0L
        }
        val total = baseMs * 100 + remainder
        remainder = total % percent
        return total / percent
    }
}
