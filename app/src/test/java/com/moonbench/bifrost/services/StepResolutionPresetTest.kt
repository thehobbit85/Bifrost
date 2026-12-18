package com.moonbench.bifrost.services

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Proxy

class StepResolutionPresetTest {
    @Test fun switchingProfilesRestoresEachPresetsOwnResolution() {
        val presets = """[
            {"name":"Charging","animationType":"BATTERY_INDICATOR","breatheWhenCharging":true,"stepResolutionPercent":175},
            {"name":"Legacy","animationType":"BREATH"},
            {"name":"Slow fade","animationType":"FADE_TRANSITION","stepResolutionPercent":50}
        ]"""
        val prefs = Proxy.newProxyInstance(
            javaClass.classLoader, arrayOf(SharedPreferences::class.java)
        ) { _, method, args ->
            check(method.name == "getString" && args[0] == "presets_json")
            presets
        } as SharedPreferences
        val profiles = AppProfileManager(prefs)

        assertEquals(175, profiles.loadPresetByName("Charging")!!.stepResolution.percent)
        assertEquals(100, profiles.loadPresetByName("Legacy")!!.stepResolution.percent)
        assertEquals(50, profiles.loadPresetByName("Slow fade")!!.stepResolution.percent)
    }
}
