package com.khoi.handlecontrol.core.app

import com.khoi.handlecontrol.core.action.ActionMapper
import com.khoi.handlecontrol.core.action.ControlAction
import com.khoi.handlecontrol.core.gesture.Gesture
import com.khoi.handlecontrol.core.gesture.GestureConfig
import com.khoi.handlecontrol.core.gesture.GestureTuning
import com.khoi.handlecontrol.core.gesture.Sensitivity

/**
 * What the user can change about gestures. Pure data, no Android types, so it is unit-tested.
 * Stored by [ControlSettings]; read by the foreground service, which applies changes live.
 */
data class GestureSettings(
    /** Gesture → action. Gestures missing from the map do nothing. */
    val mapping: Map<Gesture, ControlAction> = ActionMapper.DEFAULT_MAPPING,
    /** Gestures the engine recognises. A disabled gesture never fires, whatever it is mapped to. */
    val enabled: Set<Gesture> = DEFAULT_ENABLED,
    val sensitivity: Sensitivity = Sensitivity.MEDIUM
) {
    fun mapper(): ActionMapper = ActionMapper(mapping)

    fun engineConfig(): GestureConfig = GestureTuning.configFor(sensitivity, enabled)

    companion object {
        /** Held poses on, motion swipes off (see [GestureConfig.enabledGestures]). */
        val DEFAULT_ENABLED: Set<Gesture> = GestureConfig().enabledGestures

        /**
         * Rebuilds settings from stored enum names. Anything unknown (an enum renamed or removed
         * in a later version) falls back to the default instead of crashing.
         *
         * @param mapping gesture name → action name, only for gestures the user changed.
         * @param enabled stored gesture names, or null when never saved.
         */
        fun decode(mapping: Map<String, String>, enabled: Set<String>?, sensitivity: String?): GestureSettings {
            val actions = ActionMapper.DEFAULT_MAPPING.toMutableMap()
            for ((gestureName, actionName) in mapping) {
                val gesture = enumOrNull<Gesture>(gestureName) ?: continue
                val action = enumOrNull<ControlAction>(actionName) ?: continue
                actions[gesture] = action
            }
            return GestureSettings(
                mapping = actions,
                enabled = enabled?.mapNotNull { enumOrNull<Gesture>(it) }?.toSet() ?: DEFAULT_ENABLED,
                sensitivity = sensitivity?.let { enumOrNull<Sensitivity>(it) } ?: Sensitivity.MEDIUM
            )
        }

        private inline fun <reified T : Enum<T>> enumOrNull(name: String): T? =
            enumValues<T>().firstOrNull { it.name == name }
    }
}
