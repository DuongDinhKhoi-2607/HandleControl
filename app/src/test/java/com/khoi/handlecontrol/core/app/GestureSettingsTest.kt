package com.khoi.handlecontrol.core.app

import com.khoi.handlecontrol.core.action.ActionMapper
import com.khoi.handlecontrol.core.action.ControlAction
import com.khoi.handlecontrol.core.gesture.Gesture
import com.khoi.handlecontrol.core.gesture.GestureConfig
import com.khoi.handlecontrol.core.gesture.Sensitivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureSettingsTest {

    @Test
    fun nothing_stored_gives_defaults() {
        val s = GestureSettings.decode(emptyMap(), null, null)
        assertEquals(GestureSettings(), s)
        assertEquals(ActionMapper.DEFAULT_MAPPING, s.mapping)
        assertEquals(Sensitivity.MEDIUM, s.sensitivity)
        // Default engine config is the tuned one, unchanged.
        assertEquals(GestureConfig(), s.engineConfig())
    }

    @Test
    fun stored_action_overrides_only_that_gesture() {
        val s = GestureSettings.decode(mapOf("FIST" to "MEDIA_PLAY_PAUSE"), null, null)
        assertEquals(ControlAction.MEDIA_PLAY_PAUSE, s.mapper().map(Gesture.FIST))
        assertEquals(ControlAction.NEXT, s.mapper().map(Gesture.TWO_UP))
    }

    @Test
    fun unknown_names_fall_back_to_defaults() {
        val s = GestureSettings.decode(
            mapping = mapOf("REMOVED_GESTURE" to "NEXT", "FIST" to "REMOVED_ACTION"),
            enabled = setOf("FIST", "REMOVED_GESTURE"),
            sensitivity = "ULTRA"
        )
        assertEquals(ControlAction.PLAY_PAUSE, s.mapper().map(Gesture.FIST))
        assertEquals(setOf(Gesture.FIST), s.enabled)
        assertEquals(Sensitivity.MEDIUM, s.sensitivity)
    }

    @Test
    fun empty_enabled_set_is_kept_not_reset() {
        // The user turned every gesture off: that is a choice, not "never saved".
        val s = GestureSettings.decode(emptyMap(), emptySet(), null)
        assertTrue(s.enabled.isEmpty())
        assertTrue(s.engineConfig().enabledGestures.isEmpty())
    }

    @Test
    fun disabled_gesture_is_passed_to_engine() {
        val s = GestureSettings(enabled = GestureSettings.DEFAULT_ENABLED - Gesture.THUMB_LEFT)
        assertFalse(Gesture.THUMB_LEFT in s.engineConfig().enabledGestures)
        assertTrue(Gesture.FIST in s.engineConfig().enabledGestures)
    }
}
