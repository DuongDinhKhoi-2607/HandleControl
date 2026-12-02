package com.khoi.handlecontrol.service

import android.Manifest
import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.khoi.handlecontrol.MainActivity
import com.khoi.handlecontrol.R
import com.khoi.handlecontrol.core.action.ActionExecutor
import com.khoi.handlecontrol.core.app.AppGate
import com.khoi.handlecontrol.core.app.AppGate.recognises
import com.khoi.handlecontrol.core.app.ControlSettings
import com.khoi.handlecontrol.core.app.GestureSettings
import com.khoi.handlecontrol.core.app.OwnAppVisibility
import com.khoi.handlecontrol.core.action.ActionMapper
import com.khoi.handlecontrol.core.action.ControlAction
import com.khoi.handlecontrol.core.gesture.EngineState
import com.khoi.handlecontrol.core.gesture.Gesture
import com.khoi.handlecontrol.core.gesture.GestureEngine
import com.khoi.handlecontrol.core.gesture.HandFrame
import com.khoi.handlecontrol.core.vision.HandDetectionState
import com.khoi.handlecontrol.core.vision.HandLandmarkerHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Everything the UI and the notification need to show (Plan.md section 18 / 19). */
data class ControlStatus(
    val running: Boolean = false,
    val cameraActive: Boolean = false,
    val aiActive: Boolean = false,
    val handDetected: Boolean = false,
    val fps: Int = 0,
    /** No hand for a while: only a few frames per second are analysed to save battery. */
    val lowPower: Boolean = false,
    val engineState: EngineState = EngineState.IDLE,
    val pose: Gesture? = null,
    val holdProgress: Float = 0f,
    val lastGesture: Gesture? = null,
    val lastAction: ControlAction? = null,
    val lastResult: String? = null,
    val gestureCount: Int = 0,
    val error: String? = null,
    /** ACTIVE, TEST (inside Hand Control), or why control is paused. */
    val gate: AppGate.Decision = AppGate.Decision.ACTIVE,
    /** Gestures recognised in test mode, newest first (not executed). */
    val testLog: List<String> = emptyList()
)

/**
 * Keeps camera + MediaPipe + gesture engine alive while the user is in TikTok / YouTube / ...
 *
 * Start:  OFF → START → permission check → foreground (camera type) → camera + AI active.
 * Stop:   stop AI → stop camera → stop control → remove notification.
 *
 * Must be started while the app is visible: Android only lets a camera foreground service
 * use the camera if it was started from the foreground ("while-in-use" restriction).
 */
class HandControlForegroundService : LifecycleService() {

    private var cameraProvider: ProcessCameraProvider? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var analysisExecutor: ExecutorService? = null
    private var landmarker: HandLandmarkerHelper? = null
    private var executor: ActionExecutor? = null
    private val engine = GestureEngine()
    /** Replaced (never mutated) when the user changes the mapping; read on the result thread. */
    @Volatile
    private var mapper = ActionMapper()
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var stopping = false

    /** Screen on and unlocked. When false the camera is unbound and nothing is recognised. */
    @Volatile
    private var screenUsable = true
    private var screenReceiverRegistered = false

    /** Last time a hand was seen (or control started / screen came back), uptime ms. */
    @Volatile
    private var lastHandSeenMs = 0L
    /** Last frame handed to MediaPipe, uptime ms (analysis thread only). */
    private var lastAnalyzedMs = 0L

    /** Last gate decision seen on the analysis thread, to react only when it changes. */
    @Volatile
    private var lastDecision: AppGate.Decision? = null
    /** Set when control pauses; the engine is reset on the result thread before the next frame. */
    @Volatile
    private var engineResetPending = false

    override fun onCreate() {
        super.onCreate()
        ControlSettings.init(this)
        createNotificationChannel()
        // Settings changed in the app take effect immediately, without restarting control.
        lifecycleScope.launch {
            ControlSettings.gestureSettings.collect(::applyGestureSettings)
        }
    }

    private fun applyGestureSettings(settings: GestureSettings) {
        engine.config = settings.engineConfig()
        mapper = settings.mapper()
        // A pose half-held under the old thresholds must not finish under the new ones.
        engineResetPending = true
    }

    private fun currentDecision(): AppGate.Decision = AppGate.decide(
        filterEnabled = ControlSettings.filterEnabled.value,
        foregroundPackage = HandControlAccessibilityService.foregroundPackage.value,
        allowedPackages = ControlSettings.allowedApps.value,
        ownAppVisible = OwnAppVisibility.visible.value,
        screenUsable = screenUsable
    )

    /** Called for every camera frame (analysis thread), and on screen on/off (main thread). */
    @Synchronized
    private fun onGate(decision: AppGate.Decision) {
        if (decision == lastDecision) return
        lastDecision = decision
        // Any switch (test ↔ app ↔ paused) starts clean: a half-held pose or half-done swipe
        // must not finish in the other place (e.g. a test fist becoming Pause in TikTok).
        engineResetPending = true
        _status.update {
            it.copy(gate = decision, handDetected = false, engineState = EngineState.IDLE, pose = null, holdProgress = 0f)
        }
        refreshNotification()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_STOP) {
            stopControl()
            return START_NOT_STICKY
        }
        startControl()
        // Not sticky: a restart from the background could not open the camera anyway.
        return START_NOT_STICKY
    }

    private fun startControl() {
        if (_status.value.running) return

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            _status.value = ControlStatus(error = "Chưa có quyền Camera")
            stopSelf()
            return
        }

        try {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(ControlStatus(running = true)), type)
        } catch (e: Exception) {
            // e.g. ForegroundServiceStartNotAllowedException when started from the background.
            Log.e(TAG, "startForeground failed", e)
            _status.value = ControlStatus(error = "Không thể chạy nền: ${e.message}")
            stopSelf()
            return
        }

        stopping = false
        lastDecision = null
        engineResetPending = false
        engine.reset()
        executor = ActionExecutor(this)
        screenUsable = isScreenUsable()
        lastHandSeenMs = SystemClock.uptimeMillis()
        _status.value = ControlStatus(running = true)
        registerScreenReceiver()
        mainHandler.postDelayed(autoStopCheck, AUTO_STOP_CHECK_MS)
        startCamera()
    }

    private fun startCamera() {
        val helper = HandLandmarkerHelper(this, ::onHandResult)
        landmarker = helper
        val singleThread = Executors.newSingleThreadExecutor()
        analysisExecutor = singleThread

        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            if (stopping || landmarker !== helper) return@addListener
            try {
                val provider = future.get()
                cameraProvider = provider
                if (!provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                    fail("Thiết bị không có camera trước")
                    return@addListener
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    // MediaPipe resizes to ~224 px anyway: a bigger frame only costs copy time and battery.
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    ANALYSIS_SIZE,
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                                )
                            )
                            .build()
                    )
                    .build()
                analysis.setAnalyzer(singleThread) { proxy -> analyzeFrame(proxy, helper) }
                imageAnalysis = analysis
                if (screenUsable) {
                    bindCamera()
                } else {
                    // Started with the screen already locked (rare): bind when it is unlocked.
                    onGate(currentDecision())
                }
            } catch (e: Exception) {
                Log.e(TAG, "Camera setup failed", e)
                fail("Lỗi camera: ${e.message}")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    /** Analysis thread. Decides whether this frame goes to MediaPipe. */
    private fun analyzeFrame(proxy: ImageProxy, helper: HandLandmarkerHelper) {
        val decision = currentDecision()
        onGate(decision)
        // Outside the selected apps the frame is dropped before MediaPipe: no AI work, less battery.
        if (!decision.recognises) {
            proxy.close()
            return
        }
        // No hand for a while: analyse only a few frames per second. A hand coming back is still
        // seen within IDLE_FRAME_INTERVAL_MS, then the next frames run at full speed again.
        val now = SystemClock.uptimeMillis()
        val idle = now - lastHandSeenMs > IDLE_AFTER_MS
        if (idle != _status.value.lowPower) _status.update { it.copy(lowPower = idle) }
        if (idle && now - lastAnalyzedMs < IDLE_FRAME_INTERVAL_MS) {
            proxy.close()
            return
        }
        lastAnalyzedMs = now
        helper.detectLiveStream(proxy)
    }

    /** Main thread. Opens the camera (start, or screen unlocked again). */
    private fun bindCamera() {
        val provider = cameraProvider ?: return
        val analysis = imageAnalysis ?: return
        if (stopping || provider.isBound(analysis)) return
        try {
            // Analysis only, no Preview: nothing is drawn, frames stay in memory.
            provider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, analysis)
            _status.update { it.copy(cameraActive = true, aiActive = it.error == null) }
            refreshNotification()
        } catch (e: Exception) {
            Log.e(TAG, "Camera bind failed", e)
            fail("Lỗi camera: ${e.message}")
        }
    }

    /** Main thread. Releases the camera (screen off / locked); the AI model stays loaded. */
    private fun unbindCamera() {
        val provider = cameraProvider ?: return
        val analysis = imageAnalysis ?: return
        provider.unbind(analysis)
        _status.update { it.copy(cameraActive = false, aiActive = false, handDetected = false, fps = 0) }
    }

    // region Screen on / off

    private fun isScreenUsable(): Boolean {
        val interactive = getSystemService(PowerManager::class.java)?.isInteractive ?: true
        val locked = getSystemService(KeyguardManager::class.java)?.isKeyguardLocked ?: false
        return interactive && !locked
    }

    /**
     * SCREEN_OFF: stop at once. SCREEN_ON: usually still on the lock screen, so wait for
     * USER_PRESENT (unlocked). Without a lock screen USER_PRESENT may not come, so SCREEN_ON
     * also re-checks a moment later.
     */
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            updateScreenState()
            if (intent.action == Intent.ACTION_SCREEN_ON) {
                mainHandler.removeCallbacks(screenRecheck)
                mainHandler.postDelayed(screenRecheck, SCREEN_RECHECK_MS)
            }
        }
    }

    private val screenRecheck = Runnable { updateScreenState() }

    /** Main thread. */
    private fun updateScreenState() {
        if (stopping || !_status.value.running) return
        val usable = isScreenUsable()
        if (usable == screenUsable) return
        screenUsable = usable
        if (usable) {
            // Fresh start: no stale hold, full frame rate, auto-stop timer restarted.
            lastHandSeenMs = SystemClock.uptimeMillis()
            engineResetPending = true
            bindCamera()
        } else {
            unbindCamera()
        }
        onGate(currentDecision())
    }

    private fun registerScreenReceiver() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        screenReceiverRegistered = true
    }

    private fun unregisterScreenReceiver() {
        if (!screenReceiverRegistered) return
        unregisterReceiver(screenReceiver)
        screenReceiverRegistered = false
    }

    // endregion

    // region Auto stop

    /** Main thread, every AUTO_STOP_CHECK_MS while control runs. */
    private val autoStopCheck = object : Runnable {
        override fun run() {
            if (stopping || !_status.value.running) return
            val minutes = ControlSettings.autoStopMinutes.value
            // Screen off: the camera is already released, so there is nothing to save; the timer
            // restarts when the screen is unlocked.
            val idleMs = SystemClock.uptimeMillis() - lastHandSeenMs
            if (minutes > 0 && screenUsable && idleMs >= minutes * 60_000L) {
                Log.i(TAG, "Auto stop: no hand for $minutes min")
                stopControl()
                _status.value = ControlStatus(error = "Đã tự tắt vì không thấy tay $minutes phút")
                return
            }
            mainHandler.postDelayed(this, AUTO_STOP_CHECK_MS)
        }
    }

    // endregion

    /** Called on the MediaPipe result thread. */
    private fun onHandResult(result: HandDetectionState) {
        if (stopping) return
        if (result.errorMessage != null) {
            _status.update { it.copy(aiActive = false, error = result.errorMessage) }
            return
        }
        // A frame already in MediaPipe when the user left the selected app.
        if (!currentDecision().recognises) return
        if (result.handDetected) lastHandSeenMs = SystemClock.uptimeMillis()
        if (engineResetPending) {
            engineResetPending = false
            engine.reset()
        }

        val snapshot = engine.process(
            HandFrame(
                timestampMs = result.timestampMs,
                landmarks = result.landmarks,
                confidence = result.confidence,
                aspect = result.imageWidth.toFloat() / result.imageHeight.coerceAtLeast(1)
            )
        )

        _status.update {
            it.copy(
                aiActive = true,
                error = null,
                handDetected = result.handDetected,
                fps = result.fps,
                engineState = snapshot.state,
                pose = snapshot.pose ?: snapshot.candidate,
                holdProgress = snapshot.holdProgress
            )
        }

        val event = snapshot.event ?: return
        val decision = currentDecision()
        if (!decision.recognises) return
        val action = mapper.map(event.gesture)
        if (decision == AppGate.Decision.TEST) {
            // Test mode: show what was recognised, do not execute it.
            val line = "${event.gesture.label} → ${action.label}"
            _status.update {
                it.copy(
                    lastGesture = event.gesture,
                    lastAction = action,
                    lastResult = "Chế độ test: đã nhận, không thực hiện",
                    gestureCount = it.gestureCount + 1,
                    testLog = (listOf(line) + it.testLog).take(TEST_LOG_SIZE)
                )
            }
            refreshNotification()
            return
        }
        _status.update {
            it.copy(lastGesture = event.gesture, lastAction = action, lastResult = "…", gestureCount = it.gestureCount + 1)
        }
        executor?.execute(action) { res ->
            if (stopping) return@execute
            _status.update { it.copy(lastResult = res.message) }
            refreshNotification()
        }
    }

    private fun fail(message: String) {
        _status.update { it.copy(error = message, cameraActive = false, aiActive = false) }
        refreshNotification()
    }

    private fun stopControl() {
        stopping = true
        mainHandler.removeCallbacks(autoStopCheck)
        mainHandler.removeCallbacks(screenRecheck)
        unregisterScreenReceiver()
        // Order matters: AI first so no frame is processed against a closed landmarker.
        landmarker?.close()
        landmarker = null
        imageAnalysis?.let { analysis ->
            analysis.clearAnalyzer()
            cameraProvider?.unbind(analysis)
        }
        imageAnalysis = null
        cameraProvider = null
        analysisExecutor?.shutdown()
        analysisExecutor = null
        executor = null
        engine.reset()
        _status.value = ControlStatus()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (!stopping) stopControl()
        super.onDestroy()
    }

    // region Notification

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun buildNotification(status: ControlStatus) = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_hand)
        .setContentTitle(getString(R.string.notification_title_active))
        .setContentText(notificationText(status))
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .setContentIntent(
            PendingIntent.getActivity(
                this, 0,
                Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        )
        .addAction(
            0,
            getString(R.string.notification_action_stop),
            PendingIntent.getService(
                this, 1,
                Intent(this, HandControlForegroundService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        )
        .build()

    private fun notificationText(status: ControlStatus): String {
        status.error?.let { return "Lỗi: $it" }
        when (status.gate) {
            AppGate.Decision.TEST -> return "Chế độ test trong Hand Control: nhận cử chỉ nhưng không thực hiện."
            AppGate.Decision.NOT_SELECTED_APP -> return "Tạm dừng: chỉ hoạt động trong app đã chọn."
            AppGate.Decision.UNKNOWN_APP -> return "Tạm dừng: bật Accessibility để biết app đang mở."
            AppGate.Decision.SCREEN_OFF -> return "Tạm dừng: màn hình tắt hoặc đang khóa (camera đã tắt)."
            AppGate.Decision.ACTIVE -> Unit
        }
        val gesture = status.lastGesture ?: return "Camera + AI đang chạy. Đưa tay vào khung hình để điều khiển."
        val action = status.lastAction?.label ?: "-"
        return "Gần nhất: ${gesture.label} → $action"
    }

    private fun refreshNotification() {
        if (stopping) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, buildNotification(_status.value))
    }

    // endregion

    companion object {
        private const val TAG = "HandControlFgs"
        private const val CHANNEL_ID = "hand_control"
        private const val NOTIFICATION_ID = 1001
        private const val TEST_LOG_SIZE = 8
        private const val ACTION_STOP = "com.khoi.handlecontrol.action.STOP"

        /** Camera frame size for analysis (4:3). */
        private val ANALYSIS_SIZE = Size(640, 480)
        /** No hand for this long → low-power mode. */
        private const val IDLE_AFTER_MS = 3_000L
        /** In low-power mode, at most one frame per this interval (~5 fps). */
        private const val IDLE_FRAME_INTERVAL_MS = 200L
        private const val AUTO_STOP_CHECK_MS = 30_000L
        private const val SCREEN_RECHECK_MS = 1_000L

        private val _status = MutableStateFlow(ControlStatus())
        val status: StateFlow<ControlStatus> = _status.asStateFlow()

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, HandControlForegroundService::class.java))
        }

        fun stop(context: Context) {
            if (!_status.value.running) return
            // Delivered through onStartCommand so the service tears down in order.
            try {
                context.startService(Intent(context, HandControlForegroundService::class.java).setAction(ACTION_STOP))
            } catch (e: IllegalStateException) {
                Log.w(TAG, "stop via startService rejected, falling back to stopService", e)
                context.stopService(Intent(context, HandControlForegroundService::class.java))
            }
        }
    }
}
