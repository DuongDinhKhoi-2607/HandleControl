package com.khoi.handlecontrol.core.app

import android.content.Context
import android.content.SharedPreferences
import com.khoi.handlecontrol.core.action.ControlAction
import com.khoi.handlecontrol.core.gesture.Gesture
import com.khoi.handlecontrol.core.gesture.Sensitivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet

/**
 * User settings shared by the UI and the foreground service, persisted in SharedPreferences.
 * Call [init] once (MainActivity / service onCreate) before reading the flows.
 */
object ControlSettings {

    private const val PREFS = "control_settings"
    private const val KEY_FILTER_ENABLED = "app_filter_enabled"
    private const val KEY_ALLOWED_APPS = "allowed_apps"
    /** One key per changed gesture: "map_FIST" → "PLAY_PAUSE". */
    private const val KEY_MAPPING_PREFIX = "map_"
    private const val KEY_ENABLED_GESTURES = "enabled_gestures"
    private const val KEY_SENSITIVITY = "sensitivity"
    private const val KEY_AUTO_STOP_MINUTES = "auto_stop_minutes"

    /** Turn control off after this many minutes without seeing a hand (0 = never). */
    const val DEFAULT_AUTO_STOP_MINUTES = 10

    /** Short-video apps selected on first launch (harmless if one is not installed). */
    val DEFAULT_ALLOWED_APPS = setOf(
        "com.zhiliaoapp.musically",   // TikTok
        "com.ss.android.ugc.trill",   // TikTok (Asia)
        "com.google.android.youtube", // YouTube
        "com.instagram.android",      // Instagram
        "com.facebook.katana"         // Facebook
    )

    private var prefs: SharedPreferences? = null

    private val _filterEnabled = MutableStateFlow(true)
    /** true = control only works inside [allowedApps]; false = everywhere. */
    val filterEnabled: StateFlow<Boolean> = _filterEnabled.asStateFlow()

    private val _allowedApps = MutableStateFlow(DEFAULT_ALLOWED_APPS)
    val allowedApps: StateFlow<Set<String>> = _allowedApps.asStateFlow()

    private val _gestureSettings = MutableStateFlow(GestureSettings())
    /** Gesture → action mapping, enabled gestures and sensitivity. Applied live by the service. */
    val gestureSettings: StateFlow<GestureSettings> = _gestureSettings.asStateFlow()

    private val _autoStopMinutes = MutableStateFlow(DEFAULT_AUTO_STOP_MINUTES)
    val autoStopMinutes: StateFlow<Int> = _autoStopMinutes.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        _filterEnabled.value = p.getBoolean(KEY_FILTER_ENABLED, true)
        _allowedApps.value = p.getStringSet(KEY_ALLOWED_APPS, null)?.toSet() ?: DEFAULT_ALLOWED_APPS

        val storedMapping = p.all
            .filterKeys { it.startsWith(KEY_MAPPING_PREFIX) }
            .mapNotNull { (key, value) -> (value as? String)?.let { key.removePrefix(KEY_MAPPING_PREFIX) to it } }
            .toMap()
        _gestureSettings.value = GestureSettings.decode(
            mapping = storedMapping,
            enabled = p.getStringSet(KEY_ENABLED_GESTURES, null)?.toSet(),
            sensitivity = p.getString(KEY_SENSITIVITY, null)
        )
        _autoStopMinutes.value = p.getInt(KEY_AUTO_STOP_MINUTES, DEFAULT_AUTO_STOP_MINUTES)
    }

    fun setFilterEnabled(enabled: Boolean) {
        _filterEnabled.value = enabled
        prefs?.edit()?.putBoolean(KEY_FILTER_ENABLED, enabled)?.apply()
    }

    fun setAppAllowed(packageName: String, allowed: Boolean) {
        val updated = if (allowed) _allowedApps.value + packageName else _allowedApps.value - packageName
        _allowedApps.value = updated
        // Always store a fresh copy: SharedPreferences must not keep a reference to a mutable set.
        prefs?.edit()?.putStringSet(KEY_ALLOWED_APPS, HashSet(updated))?.apply()
    }

    // region Gestures

    fun setAction(gesture: Gesture, action: ControlAction) {
        _gestureSettings.update { it.copy(mapping = it.mapping + (gesture to action)) }
        prefs?.edit()?.putString(KEY_MAPPING_PREFIX + gesture.name, action.name)?.apply()
    }

    fun setGestureEnabled(gesture: Gesture, enabled: Boolean) {
        val updated = _gestureSettings.updateAndGet {
            it.copy(enabled = if (enabled) it.enabled + gesture else it.enabled - gesture)
        }
        prefs?.edit()?.putStringSet(KEY_ENABLED_GESTURES, updated.enabled.mapTo(HashSet()) { it.name })?.apply()
    }

    fun setSensitivity(sensitivity: Sensitivity) {
        _gestureSettings.update { it.copy(sensitivity = sensitivity) }
        prefs?.edit()?.putString(KEY_SENSITIVITY, sensitivity.name)?.apply()
    }

    /** Back to the default mapping, enabled gestures and sensitivity. */
    fun resetGestureSettings() {
        _gestureSettings.value = GestureSettings()
        val p = prefs ?: return
        val editor = p.edit()
        p.all.keys.filter { it.startsWith(KEY_MAPPING_PREFIX) }.forEach { editor.remove(it) }
        editor.remove(KEY_ENABLED_GESTURES).remove(KEY_SENSITIVITY).apply()
    }

    /** @param minutes 0 = never stop automatically. */
    fun setAutoStopMinutes(minutes: Int) {
        val value = minutes.coerceAtLeast(0)
        _autoStopMinutes.value = value
        prefs?.edit()?.putInt(KEY_AUTO_STOP_MINUTES, value)?.apply()
    }

    // endregion
}
