package com.khoi.handlecontrol.core.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureTuningTest {

    private val enabled = GestureConfig().enabledGestures
    private val low = GestureTuning.configFor(Sensitivity.LOW, enabled)
    private val medium = GestureTuning.configFor(Sensitivity.MEDIUM, enabled)
    private val high = GestureTuning.configFor(Sensitivity.HIGH, enabled)

    @Test
    fun medium_is_the_tuned_default() {
        assertEquals(GestureConfig(), medium)
    }

    @Test
    fun high_reacts_faster_low_slower() {
        assertTrue(high.staticHoldMs < medium.staticHoldMs && medium.staticHoldMs < low.staticHoldMs)
        assertTrue(high.fistHoldMs < medium.fistHoldMs && medium.fistHoldMs < low.fistHoldMs)
        assertTrue(high.swipeMinDistanceVertical < low.swipeMinDistanceVertical)
        assertTrue(high.minConfidence < low.minConfidence)
    }

    @Test
    fun fist_still_held_longer_than_other_poses_at_every_level() {
        // The hand passes through a fist on its way to Like / Back: that order must survive tuning.
        for (c in listOf(low, medium, high)) {
            assertTrue(c.fistHoldMs > c.staticHoldMs)
            assertTrue(c.thumbLeftHoldMs > c.staticHoldMs)
        }
    }

    @Test
    fun cooldowns_do_not_change() {
        for (c in listOf(low, high)) {
            assertEquals(medium.actionGapMs, c.actionGapMs)
            assertEquals(medium.staticCooldownMs, c.staticCooldownMs)
            assertEquals(medium.swipeCooldownMs, c.swipeCooldownMs)
        }
    }

    @Test
    fun high_sensitivity_fires_a_shorter_hold() {
        // A fist held 650 ms: too short at MEDIUM (800 ms), enough at HIGH (600 ms).
        fun firesAfter(config: GestureConfig, holdMs: Long): Boolean {
            val engine = GestureEngine(config)
            val fist = SyntheticHand.build(SyntheticHand.Pose.FIST)
            var fired = false
            var t = 1_000L
            val end = t + holdMs
            while (t < end) {
                val snap = engine.process(HandFrame(t, fist, 0.95f, aspect = 1f))
                if (snap.event?.gesture == Gesture.FIST) fired = true
                t += 33L
            }
            return fired
        }
        assertTrue(firesAfter(high, 650L))
        assertTrue(!firesAfter(medium, 650L))
    }
}
