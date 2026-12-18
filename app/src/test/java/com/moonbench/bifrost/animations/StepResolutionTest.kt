package com.moonbench.bifrost.animations

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StepResolutionTest {
    @Test fun sliderIncludesBothEndpointsAndTheOriginalHundredPercent() {
        val stops = listOf(10, 25, 50, 75, 100, 125, 150, 175, 200, 225, 250,
            275, 300, 325, 350, 375, 400, 425, 450, 475, 500)
        assertEquals(stops, StepResolution.options.map { it.percent })
        for (stop in stops) {
            val stored = JSONObject().put("stepResolutionPercent", stop)
            assertEquals(stop, StepResolution.fromJson(stored).percent)
        }
    }

    @Test fun endpointsUseOneTenthAndFiveTimesTheOriginalSteps() {
        val lowest = StepResolution.fromPercent(10)
        val clock = StepClock()
        assertEquals(300L, clock.nextDelayMs(30, lowest))
        assertEquals(10.0, lowest.scale, 0.0)
        val highest = StepResolution.fromPercent(500)
        assertEquals(6L, clock.nextDelayMs(30, highest))
        assertEquals(0.2, highest.scale, 0.0)
        assertEquals(16L, List(5) { clock.nextDelayMs(16, highest) }.sum())
    }

    @Test fun oldAndInvalidPresetsKeepOriginalTiming() {
        for (value in listOf(null, "bad", -1, 0, 9999)) {
            val resolution = StepResolution.fromJson(JSONObject().put("stepResolutionPercent", value))
            val clock = StepClock()
            assertEquals(30L, clock.nextDelayMs(30, resolution))
            assertEquals(16L, clock.nextDelayMs(16, resolution))
            assertEquals(50L, clock.nextDelayMs(50, resolution))
            assertEquals(250L, clock.nextDelayMs(250, resolution))
            assertEquals(1.0, resolution.scale, 0.0)
            assertEquals(0.11f, resolution.blend(0.11f), 0f)
        }
    }

    @Test fun doubleResolutionSplitsEachBreathingStepInTwo() {
        val resolution = StepResolution.fromJson(JSONObject("""{"stepResolutionPercent":200}"""))
        val clock = StepClock()
        assertEquals(15L, clock.nextDelayMs(30, resolution))
        assertEquals(0.055, 0.11 * resolution.scale, 1e-9)
        assertEquals(0.04, 0.08 * resolution.scale, 1e-9)
        assertEquals(8L, clock.nextDelayMs(16, resolution))
        assertEquals(0.03, 0.06 * resolution.scale, 1e-9)
    }

    @Test fun changingResolutionDiscardsThePreviousFractionalDelay() {
        val clock = StepClock()
        clock.nextDelayMs(16, StepResolution.fromPercent(475))
        assertEquals(60L, clock.nextDelayMs(30, StepResolution.fromPercent(50)))
    }

    @Test fun everySliderPositionCoversTheSameDistanceInTheSameTime() {
        for (option in StepResolution.options) {
            // At N%, N updates must cover exactly 100 of the original updates.
            for (baseMs in listOf(16L, 30L, 50L, 250L)) {
                val clock = StepClock()
                var elapsed = 0L
                var progress = 0.0
                repeat(option.percent) {
                    val delay = clock.nextDelayMs(baseMs, option)
                    assertTrue(delay > 0)
                    elapsed += delay
                    progress += option.scale
                }
                assertEquals(100 * baseMs, elapsed)
                assertEquals(100.0, progress, 1e-8)
            }
        }
    }

    @Test fun finerStepsPreserveSparkleDecayAndChanceOverTime() {
        val timing = StepResolution.fromPercent(200)
        assertEquals(25L, StepClock().nextDelayMs(50, timing))
        val retained = 1f - timing.blend(0.1f)
        assertEquals(0.9f, retained * retained, 1e-6f)
        val noSpark = 1f - timing.blend(0.06f)
        assertEquals(0.94f, noSpark * noSpark, 1e-6f)
    }

    @Test fun coarseFadesKeepMovingWhenAStepCrossesAnEndpoint() {
        val fade = FadeProgress()
        val coarse = StepResolution.fromPercent(10)
        // At half speed each 300 ms step traverses 30% of the fade.
        repeat(5) { fade.advance(0.5f, coarse) }
        assertEquals(0.5f, fade.value, 1e-6f)
        repeat(5) { fade.advance(0.5f, coarse) }
        assertEquals(1f, fade.value, 1e-6f)
    }

    @Test fun defaultFadeStillLandsExactlyOnTheOriginalEndpoints() {
        val fade = FadeProgress()
        repeat(34) { fade.advance(0.5f, StepResolution.DEFAULT) }
        assertEquals(1f, fade.value, 0f)
        repeat(34) { fade.advance(0.5f, StepResolution.DEFAULT) }
        assertEquals(0f, fade.value, 0f)
    }

    @Test fun fineStepsStillReachNearbyBrightnessAndColorTargets() {
        val resolution = StepResolution.fromPercent(500)
        val factor = resolution.blend(0.11f)
        var rising = 0
        var falling = 15
        repeat(100) {
            rising = resolution.interpolateChannel(rising, 15, factor)
            falling = resolution.interpolateChannel(falling, 0, factor)
        }
        assertEquals(15, rising)
        assertEquals(0, falling)
        assertEquals(0, resolution.interpolateChannel(0, 15, 0f))
    }

    @Test fun batterySliderAppearsForEitherBreathingSwitch() {
        val battery = LedAnimationType.BATTERY_INDICATOR
        assertFalse(battery.supportsStepResolution(false, false))
        assertTrue(battery.supportsStepResolution(true, false))
        assertTrue(battery.supportsStepResolution(false, true))
        assertTrue(battery.supportsStepResolution(true, true))
    }

    @Test fun sliderIsForInterpolatedEffects() {
        assertTrue(LedAnimationType.BREATH.supportsStepResolution(false, false))
        assertTrue(LedAnimationType.RAINBOW.supportsStepResolution(false, false))
        assertTrue(LedAnimationType.FADE_TRANSITION.supportsStepResolution(false, false))
        assertTrue(LedAnimationType.SPARKLE.supportsStepResolution(false, false))
        assertTrue(LedAnimationType.PIPBOY.supportsStepResolution(false, false))
        assertTrue(LedAnimationType.CPU_TEMPERATURE.supportsStepResolution(false, false))
        assertFalse(LedAnimationType.STROBE.supportsStepResolution(true, true))
        assertFalse(LedAnimationType.PULSE.supportsStepResolution(true, true))
        assertFalse(LedAnimationType.STATIC.supportsStepResolution(true, true))
    }
}
