package com.khoi.handlecontrol.security

import com.khoi.handlecontrol.core.action.ControlAction
import com.khoi.handlecontrol.core.app.AppGate
import com.khoi.handlecontrol.core.app.AppGate.Decision
import com.khoi.handlecontrol.core.app.AppGate.recognises
import com.khoi.handlecontrol.core.app.ControlSettings
import com.khoi.handlecontrol.core.app.GestureSettings
import com.khoi.handlecontrol.core.gesture.EngineState
import com.khoi.handlecontrol.core.gesture.Gesture
import com.khoi.handlecontrol.core.gesture.GestureEngine
import com.khoi.handlecontrol.core.gesture.HandFrame
import com.khoi.handlecontrol.core.gesture.Sensitivity
import com.khoi.handlecontrol.core.gesture.StaticGestureClassifier
import com.khoi.handlecontrol.core.gesture.SyntheticHand
import com.khoi.handlecontrol.core.vision.LandmarkPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Security & privacy invariants for Hand Control.
 * Guards manifest permissions, accessibility least-privilege, fail-closed gating,
 * and resilience against malformed/adversarial inputs.
 */
class SecurityInvariantsTest {

    private fun projectFile(relativePath: String): File {
        val fromModule = File(relativePath)
        if (fromModule.exists()) return fromModule
        val fromRoot = File("app/$relativePath")
        assertTrue("Missing file: $relativePath", fromRoot.exists())
        return fromRoot
    }

    private fun parseXml(file: File): Element {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        return factory.newDocumentBuilder().parse(file).documentElement
    }

    private fun elementsByTag(root: Element, tag: String): List<Element> {
        val nodes = root.getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    // --- 1. Manifest & Least-Privilege Invariants ---------------------------

    @Test
    fun manifest_strips_network_permissions_and_disables_backup() {
        val manifest = parseXml(projectFile("src/main/AndroidManifest.xml"))

        val app = elementsByTag(manifest, "application").single()
        assertEquals(
            "allowBackup must be false so local settings are not extracted",
            "false",
            app.getAttributeNS(ANDROID_NS, "allowBackup")
        )

        val permissions = elementsByTag(manifest, "uses-permission")
        val stripped = permissions
            .filter { it.getAttributeNS(TOOLS_NS, "node") == "remove" }
            .map { it.getAttributeNS(ANDROID_NS, "name") }
            .toSet()

        assertTrue("INTERNET must be explicitly stripped", "android.permission.INTERNET" in stripped)
        assertTrue(
            "ACCESS_NETWORK_STATE must be explicitly stripped",
            "android.permission.ACCESS_NETWORK_STATE" in stripped
        )

        // Also check merged debug manifest when present (after processDebugManifest).
        val mergedFile = File("build/intermediates/merged_manifests/debug/processDebugManifest/AndroidManifest.xml")
            .takeIf { it.exists() }
        if (mergedFile != null) {
            val merged = parseXml(mergedFile)
            val mergedPerms = elementsByTag(merged, "uses-permission")
                .map { it.getAttributeNS(ANDROID_NS, "name") }
                .toSet()
            assertFalse("Merged APK must NOT contain INTERNET", "android.permission.INTERNET" in mergedPerms)
            assertFalse(
                "Merged APK must NOT contain ACCESS_NETWORK_STATE",
                "android.permission.ACCESS_NETWORK_STATE" in mergedPerms
            )
        }
    }

    @Test
    fun manifest_requests_only_minimal_permissions() {
        val manifest = parseXml(projectFile("src/main/AndroidManifest.xml"))
        val grantedPerms = elementsByTag(manifest, "uses-permission")
            .filter { it.getAttributeNS(TOOLS_NS, "node") != "remove" }
            .map { it.getAttributeNS(ANDROID_NS, "name") }
            .toSet()

        val allowedMinimalSet = setOf(
            "android.permission.CAMERA",
            "android.permission.FOREGROUND_SERVICE",
            "android.permission.FOREGROUND_SERVICE_CAMERA",
            "android.permission.POST_NOTIFICATIONS"
        )
        assertEquals(
            "Unexpected extra permission declared in AndroidManifest.xml",
            allowedMinimalSet,
            grantedPerms
        )
    }

    @Test
    fun manifest_keeps_services_non_exported_and_protected() {
        val manifest = parseXml(projectFile("src/main/AndroidManifest.xml"))
        val services = elementsByTag(manifest, "service")
            .filter { it.getAttributeNS(TOOLS_NS, "node") != "remove" }

        val fgs = services.single { it.getAttributeNS(ANDROID_NS, "name").endsWith("HandControlForegroundService") }
        assertEquals("false", fgs.getAttributeNS(ANDROID_NS, "exported"))
        assertEquals("camera", fgs.getAttributeNS(ANDROID_NS, "foregroundServiceType"))

        val a11y = services.single { it.getAttributeNS(ANDROID_NS, "name").endsWith("HandControlAccessibilityService") }
        assertEquals("false", a11y.getAttributeNS(ANDROID_NS, "exported"))
        assertEquals(
            "android.permission.BIND_ACCESSIBILITY_SERVICE",
            a11y.getAttributeNS(ANDROID_NS, "permission")
        )
    }

    @Test
    fun accessibility_config_cannot_read_window_content_or_keystrokes() {
        val config = parseXml(projectFile("src/main/res/xml/hand_control_accessibility_service.xml"))

        val retrieveContent = config.getAttributeNS(ANDROID_NS, "canRetrieveWindowContent")
        assertTrue(
            "AccessibilityService must NOT request canRetrieveWindowContent",
            retrieveContent.isEmpty() || retrieveContent == "false"
        )

        val eventTypes = config.getAttributeNS(ANDROID_NS, "accessibilityEventTypes")
        assertEquals("Only typeWindowStateChanged should be observed", "typeWindowStateChanged", eventTypes)
        assertFalse(eventTypes.contains("typeViewTextChanged"))
        assertFalse(eventTypes.contains("typeNotificationStateChanged"))
        assertFalse(eventTypes.contains("typeAllMask"))
    }

    // --- 2. Fail-Closed AppGate & Privacy Invariants ------------------------

    @Test
    fun app_gate_always_blocks_when_screen_off_or_locked() {
        val allowed = setOf("com.zhiliaoapp.musically", "com.khoi.handlecontrol")
        val packages = listOf("com.zhiliaoapp.musically", "com.khoi.handlecontrol", "com.android.settings", null)
        for (filterEnabled in listOf(true, false)) {
            for (ownVisible in listOf(true, false)) {
                for (pkg in packages) {
                    val decision = AppGate.decide(
                        filterEnabled = filterEnabled,
                        foregroundPackage = pkg,
                        allowedPackages = allowed,
                        ownAppVisible = ownVisible,
                        screenUsable = false
                    )
                    assertEquals(Decision.SCREEN_OFF, decision)
                    assertFalse(decision.recognises)
                }
            }
        }
    }

    @Test
    fun app_gate_never_executes_on_own_app_even_if_allowlisted() {
        val ownPkg = "com.khoi.handlecontrol"
        val allowlistWithSelf = ControlSettings.DEFAULT_ALLOWED_APPS + ownPkg
        for (filterEnabled in listOf(true, false)) {
            val decision = AppGate.decide(
                filterEnabled = filterEnabled,
                foregroundPackage = ownPkg,
                allowedPackages = allowlistWithSelf,
                ownAppVisible = true,
                screenUsable = true
            )
            assertEquals(Decision.TEST, decision)
        }
    }

    @Test
    fun default_allowed_apps_exclude_sensitive_and_system_apps() {
        val sensitiveApps = listOf(
            "com.khoi.handlecontrol",
            "com.android.settings",
            "com.android.systemui",
            "com.VCB",
            "com.mbmobile",
            "vn.com.techcombank.bb.app",
            "com.mservice.momotransfer"
        )
        for (pkg in sensitiveApps) {
            assertFalse("$pkg must not be in DEFAULT_ALLOWED_APPS", pkg in ControlSettings.DEFAULT_ALLOWED_APPS)
            val decision = AppGate.decide(
                filterEnabled = true,
                foregroundPackage = pkg,
                allowedPackages = ControlSettings.DEFAULT_ALLOWED_APPS
            )
            assertEquals(Decision.NOT_SELECTED_APP, decision)
            assertFalse(decision.recognises)
        }
    }

    // --- 3. Input Validation & Malformed Data Resilience --------------------

    @Test
    fun gesture_settings_decode_survives_malformed_and_hostile_input() {
        val decoded = GestureSettings.decode(
            mapping = mapOf(
                "" to "",
                "'; DROP TABLE settings;--" to "NEXT",
                "FIST" to "EXEC_SHELL",
                "POINT_UP" to "VOLUME_DOWN"
            ),
            enabled = setOf("", "INVALID_ENUM", "POINT_UP"),
            sensitivity = "EXTREME_INVALID"
        )
        assertEquals(ControlAction.PLAY_PAUSE, decoded.mapper().map(Gesture.FIST))
        assertEquals(ControlAction.VOLUME_DOWN, decoded.mapper().map(Gesture.POINT_UP))
        assertEquals(setOf(Gesture.POINT_UP), decoded.enabled)
        assertEquals(Sensitivity.MEDIUM, decoded.sensitivity)
    }

    @Test
    fun gesture_engine_survives_nan_infinity_and_corrupted_frames_without_firing() {
        val engine = GestureEngine()
        val validFist = SyntheticHand.build(SyntheticHand.Pose.FIST)

        val corruptedLandmarks = listOf(
            emptyList(),
            validFist.take(10),
            List(21) { LandmarkPoint(Float.NaN, Float.NaN) },
            List(21) { LandmarkPoint(Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY) },
            validFist.mapIndexed { idx, p -> if (idx == 0) LandmarkPoint(Float.NaN, 0.5f) else p },
            List(21) { LandmarkPoint(-5f, 5f) }
        )

        var t = 1_000L
        for (landmarks in corruptedLandmarks) {
            assertFalse(StaticGestureClassifier.isWholeHandInFrame(landmarks, 1f, 0.02f, 0.025f))
            if (landmarks.size == 21 && landmarks.any { !it.x.isFinite() || !it.y.isFinite() }) {
                assertNull(StaticGestureClassifier.classify(landmarks, 1f))
            }
            val snap = engine.process(HandFrame(t, landmarks, confidence = 0.99f, aspect = 1f))
            assertNull("Corrupted landmarks must never fire a gesture", snap.event)
            t += 33L
        }

        // Corrupted metadata (NaN/negative confidence, zero/negative/NaN aspect).
        val badFrames = listOf(
            HandFrame(t, validFist, confidence = Float.NaN, aspect = 1f),
            HandFrame(t + 33L, validFist, confidence = -1f, aspect = 1f),
            HandFrame(t + 66L, validFist, confidence = 0.99f, aspect = Float.NaN),
            HandFrame(t + 99L, validFist, confidence = 0.99f, aspect = -2f),
            HandFrame(t + 132L, validFist, confidence = 0.99f, aspect = 0f)
        )
        for (frame in badFrames) {
            val snap = engine.process(frame)
            assertNull("Malformed frame metadata must not fire a gesture", snap.event)
        }
        assertTrue(engine.process(HandFrame(t + 1_000L, emptyList(), 0f, 1f)).state == EngineState.IDLE)
    }

    @Test
    fun gesture_engine_handles_non_monotonic_timestamps_safely() {
        val engine = GestureEngine()
        val fist = SyntheticHand.build(SyntheticHand.Pose.FIST)

        // Feed out-of-order / duplicate timestamps; engine must not crash or fire prematurely.
        val timestamps = listOf(5_000L, 5_000L, 4_000L, 4_500L, 4_800L)
        for (ts in timestamps) {
            val snap = engine.process(HandFrame(ts, fist, confidence = 0.95f, aspect = 1f))
            assertNull(snap.event)
        }
    }

    companion object {
        private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
        private const val TOOLS_NS = "http://schemas.android.com/tools"
    }
}

