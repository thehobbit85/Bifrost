package com.moonbench.bifrost.animations

import android.graphics.Color
import android.os.Handler
import android.os.Looper
import com.moonbench.bifrost.tools.LedController
import kotlin.math.roundToInt

class FadeTransitionAnimation(
    ledController: LedController,
    initialColor: Int,
    initialRightColor: Int = initialColor,
    initialEndColor: Int = DEFAULT_END_COLOR,
    initialEndRightColor: Int = initialEndColor
) : LedAnimation(ledController) {

    companion object {
        const val DEFAULT_END_COLOR: Int = 0xFF00FFFF.toInt()
    }

    override val type: LedAnimationType = LedAnimationType.FADE_TRANSITION
    override val needsColorSelection: Boolean = true

    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var targetColor: Int = initialColor
    private var targetRightColor: Int = initialRightColor
    private var endColor: Int = initialEndColor
    private var endRightColor: Int = initialEndRightColor
    private var targetBrightness: Int = 255
    private var speed: Float = 0.5f
    private val progress = FadeProgress()

    override fun setTargetColor(color: Int) {
        targetColor = color
    }

    override fun setTargetRightColor(color: Int) {
        targetRightColor = color
    }

    override fun setFadeEndColor(color: Int) {
        endColor = color
    }

    override fun setFadeEndRightColor(color: Int) {
        endRightColor = color
    }

    override fun setTargetBrightness(brightness: Int) {
        targetBrightness = brightness.coerceIn(0, 255)
    }

    override fun setSpeed(speed: Float) {
        this.speed = speed.coerceIn(0f, 1f)
    }

    private val runnable = object : Runnable {
        override fun run() {
            if (!running) return

            val currentLeftColor = lerpColor(targetColor, endColor, progress.value)
            val currentRightColor = lerpColor(targetRightColor, endRightColor, progress.value)

            val globalScale = targetBrightness / 255f

            val lr = (Color.red(currentLeftColor) * globalScale).roundToInt().coerceIn(0, 255)
            val lg = (Color.green(currentLeftColor) * globalScale).roundToInt().coerceIn(0, 255)
            val lb = (Color.blue(currentLeftColor) * globalScale).roundToInt().coerceIn(0, 255)

            val rr = (Color.red(currentRightColor) * globalScale).roundToInt().coerceIn(0, 255)
            val rg = (Color.green(currentRightColor) * globalScale).roundToInt().coerceIn(0, 255)
            val rb = (Color.blue(currentRightColor) * globalScale).roundToInt().coerceIn(0, 255)

            ledController.setLedColor(lr, lg, lb,
                leftTop = true, leftBottom = true,
                rightTop = false, rightBottom = false)
            ledController.setLedColor(rr, rg, rb,
                leftTop = false, leftBottom = false,
                rightTop = true, rightBottom = true)

            val timing = stepResolution
            progress.advance(speed, timing)
            handler.postDelayed(this, stepDelayMs(30L, targetBrightness, timing))
        }
    }

    override fun start() {
        if (running) return
        running = true
        handler.post(runnable)
    }

    override fun stop() {
        running = false
        handler.removeCallbacksAndMessages(null)
        ledController.setLedColor(
            0,
            0,
            0,
            leftTop = true,
            leftBottom = true,
            rightTop = true,
            rightBottom = true
        )
    }

}

internal class FadeProgress {
    var value = 0f
        private set
    private var direction = 1

    fun advance(speed: Float, resolution: StepResolution) {
        val speedFactor = 0.01f + 0.04f * speed
        value += speedFactor * direction * resolution.scale.toFloat()
        // At coarse resolutions, discarding the portion beyond an endpoint can
        // add hundreds of milliseconds per cycle. Keep the original 100% behavior.
        if (value >= 1f) {
            value = if (resolution == StepResolution.DEFAULT) 1f else 2f - value
            direction = -1
        } else if (value <= 0f) {
            value = if (resolution == StepResolution.DEFAULT) 0f else -value
            direction = 1
        }
    }
}