package com.khoi.handlecontrol.core.gesture

import kotlin.math.roundToLong

/** How easily gestures fire. [MEDIUM] is exactly the tuned [GestureConfig] defaults. */
enum class Sensitivity(val label: String) {
    /** Hold longer, move further and faster: fewer false triggers, slower to react. */
    LOW("Thấp"),
    MEDIUM("Vừa"),
    /** Shorter holds, shorter swipes: reacts faster, more false triggers. */
    HIGH("Cao")
}

/**
 * Turns a few user-facing settings into a full [GestureConfig].
 * Only recognition thresholds are scaled; cooldowns are not, because they stop one movement
 * from firing twice whatever the sensitivity.
 */
object GestureTuning {

    fun configFor(
        sensitivity: Sensitivity,
        enabledGestures: Set<Gesture>,
        base: GestureConfig = GestureConfig()
    ): GestureConfig {
        val tuned = when (sensitivity) {
            Sensitivity.MEDIUM -> base
            Sensitivity.HIGH -> base.scaled(hold = 0.75f, motion = 0.85f, maxSpeed = 1.2f, minConfidence = 0.60f)
            Sensitivity.LOW -> base.scaled(hold = 1.3f, motion = 1.15f, maxSpeed = 0.85f, minConfidence = 0.80f)
        }
        return tuned.copy(enabledGestures = enabledGestures)
    }

    /**
     * @param hold multiplier for static hold times.
     * @param motion multiplier for swipe distance and speed.
     * @param maxSpeed multiplier for the speed under which a pose still counts as held.
     */
    private fun GestureConfig.scaled(hold: Float, motion: Float, maxSpeed: Float, minConfidence: Float) = copy(
        minConfidence = minConfidence,
        staticHoldMs = (staticHoldMs * hold).roundToLong(),
        fistHoldMs = (fistHoldMs * hold).roundToLong(),
        thumbLeftHoldMs = (thumbLeftHoldMs * hold).roundToLong(),
        staticMaxSpeed = staticMaxSpeed * maxSpeed,
        swipeMinDistance = swipeMinDistance * motion,
        swipeMinDistanceVertical = swipeMinDistanceVertical * motion,
        swipeMinVelocityHorizontal = swipeMinVelocityHorizontal * motion,
        swipeMinVelocity = swipeMinVelocity * motion
    )
}
