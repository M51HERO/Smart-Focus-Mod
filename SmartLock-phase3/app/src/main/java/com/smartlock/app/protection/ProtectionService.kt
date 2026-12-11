package com.smartlock.app.protection

import android.Manifest
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.smartlock.app.R
import com.smartlock.app.admin.AndroidAdminPolicy
import com.smartlock.app.admin.LockResult
import com.smartlock.app.admin.ScreenLocker
import com.smartlock.app.recognition.FaceTemplate
import com.smartlock.app.recognition.MatchStabilizer
import com.smartlock.app.recognition.RecognitionFrame
import com.smartlock.app.recognition.onnx.FailureKind
import com.smartlock.app.recognition.onnx.RecognitionAnalyzer
import com.smartlock.app.recognition.onnx.RecognitionEvent
import com.smartlock.app.settings.RecognitionSettingsRepository
import com.smartlock.app.settings.SettingsRepository
import com.smartlock.app.settings.currentMinuteOfDay
import com.smartlock.app.storage.TemplateStore
import com.smartlock.app.ui.MainActivity
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Phase 4: the protection loop. A camera-type foreground service (Android requires one for camera use outside the
 * visible app, and shows its notification the whole time). While protection is on, the time is inside the window and
 * the phone is in use (screen on, unlocked) it analyses front-camera frames; when the registered owner is confirmed
 * it locks the screen with the official device-admin API (see [ProtectionEngine]).
 *
 * Honest limits (Android rules, not choices): the service must be started while the app is on screen (Android 11+),
 * it is not restarted after a reboot or after the system kills the app (the user opens the app and it resumes), and
 * some phone makers' battery savers stop background services anyway.
 *
 * Everything below runs on the main thread; camera frames arrive on the analysis thread and are posted over.
 * Nothing is saved or sent: frames and embeddings live in memory for one pass only.
 */
class ProtectionService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val engine = ProtectionEngine()
    private val stabilizer = MatchStabilizer()
    private val lifecycleOwner = ServiceLifecycleOwner()

    private lateinit var settingsRepository: SettingsRepository
    private lateinit var adminPolicy: AndroidAdminPolicy
    private lateinit var screenLocker: ScreenLocker

    private var template: FaceTemplate? = null
    private var threshold = RecognitionSettingsRepository.DEFAULT_THRESHOLD
    private var loadedOwnerDataVersion = 0
    private val failureStreak = FailureStreak(FAILURE_LIMIT)
    private var idleSinceMs: Long? = null

    private var started = false
    private var destroyed = false
    private var receiverRegistered = false
    private var lastNotifiedState: MonitoringState? = null

    private var cameraProvider: ProcessCameraProvider? = null
    private var cameraRequestPending = false
    private var analysisExecutor: ExecutorService? = null
    private var analyzer: RecognitionAnalyzer? = null
    private var imageAnalysis: ImageAnalysis? = null

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            if (!destroyed) mainHandler.postDelayed(this, TICK_MS)
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // The user just unlocked the phone: give them a short grace before any automatic lock.
            if (intent.action == Intent.ACTION_USER_PRESENT) engine.onUserActive(SystemClock.elapsedRealtime())
            refresh()
        }
    }

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        adminPolicy = AndroidAdminPolicy(this)
        screenLocker = ScreenLocker(adminPolicy)
        lifecycleOwner.moveTo(Lifecycle.State.STARTED)
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            // From the notification's stop button: switching protection off is always one tap away.
            settingsRepository.setEnabled(false)
            stopSelf()
            return START_NOT_STICKY
        }
        if (started) {
            refresh()
            return START_NOT_STICKY
        }

        // Android requires startForeground() soon after startForegroundService(), so it comes before any early exit.
        // Android 14+ refuses a camera-type foreground service without the camera permission (that is the failure case).
        val cameraGranted =
            ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (!enterForeground()) {
            return giveUp(
                getString(
                    if (cameraGranted) R.string.protection_problem_foreground
                    else R.string.protection_problem_camera_permission
                )
            )
        }
        if (!cameraGranted) return giveUp(getString(R.string.protection_problem_camera_permission))
        loadedOwnerDataVersion = ProtectionRuntime.ownerDataVersionNow
        val owner = TemplateStore(this).load()
            ?: return giveUp(getString(R.string.protection_problem_no_face))

        template = owner
        threshold = RecognitionSettingsRepository(this).matchThreshold()
        ProtectionRuntime.problem = null
        ProtectionRuntime.running = true
        started = true

        // Protection was just switched on (or resumed) by the user: start with a grace period.
        engine.onUserActive(SystemClock.elapsedRealtime())

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        receiverRegistered = true

        mainHandler.post(tick)
        return START_NOT_STICKY
    }

    /** Protection cannot run: record why, switch it off so the screen does not claim to be protected, and stop. */
    private fun giveUp(reason: String): Int {
        stopWithProblem(reason)
        return START_NOT_STICKY
    }

    private fun stopWithProblem(reason: String) {
        ProtectionRuntime.problem = reason
        template = null // frames still in flight must not be matched against data that is gone
        settingsRepository.setEnabled(false)
        stopSelf()
    }

    /**
     * The face template or the threshold was changed on a screen (re-registered, deleted, slider moved): load the
     * current values so the running service never keeps matching against a face the user has deleted or replaced.
     */
    private fun reloadOwnerDataIfChanged() {
        val version = ProtectionRuntime.ownerDataVersionNow
        if (version == loadedOwnerDataVersion) return
        loadedOwnerDataVersion = version
        val fresh = TemplateStore(this).load()
        if (fresh == null) {
            stopWithProblem(getString(R.string.protection_problem_no_face))
            return
        }
        template = fresh
        threshold = RecognitionSettingsRepository(this).matchThreshold()
        stabilizer.reset()
    }

    private fun enterForeground(): Boolean = try {
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(getString(R.string.protection_notif_starting)),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA,
        )
        true
    } catch (e: Exception) {
        false
    }

    // ---- the loop: decide what the camera should be doing right now ----

    private fun refresh() {
        if (destroyed || !started) return
        val settings = settingsRepository.load()
        val state = monitoringState(
            settings = settings,
            minuteOfDay = currentMinuteOfDay(),
            adminActive = adminPolicy.isAdminActive(),
            deviceInUse = isDeviceInUse(),
        )
        ProtectionRuntime.state = state
        if (state != lastNotifiedState) {
            lastNotifiedState = state
            if (ProtectionRuntime.problem == null) updateNotification(state)
        }
        reloadOwnerDataIfChanged()
        if (destroyed || template == null) return // reloading may have stopped the service

        val now = SystemClock.elapsedRealtime()
        if (state == MonitoringState.RUN) idleSinceMs = null else if (idleSinceMs == null) idleSinceMs = now

        when (state) {
            MonitoringState.STOP_SERVICE -> {
                if (settings.enabled) settingsRepository.setEnabled(false)
                stopSelf()
            }
            MonitoringState.RUN -> ensureCameraBound()
            MonitoringState.WAIT_DEVICE_IDLE, MonitoringState.WAIT_OUTSIDE_WINDOW -> {
                unbindCamera()
                // Frees the two loaded models (about 40 MB) once nothing needs them (see shouldReleaseModels).
                if (shouldReleaseModels(state, now - (idleSinceMs ?: now))) releaseRecognition()
            }
        }
    }

    /** Screen on AND phone unlocked. A lock screen never needs locking again. */
    private fun isDeviceInUse(): Boolean {
        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        return power.isInteractive && !keyguard.isKeyguardLocked
    }

    // ---- camera ----

    private fun ensureCameraBound() {
        val provider = cameraProvider
        val existing = imageAnalysis
        if (provider != null && existing != null && provider.isBound(existing)) return
        if (cameraRequestPending) return
        cameraRequestPending = true
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            cameraRequestPending = false
            if (destroyed || ProtectionRuntime.state != MonitoringState.RUN) return@addListener
            val loaded = try {
                future.get()
            } catch (e: Exception) {
                return@addListener // tried again on the next tick
            }
            cameraProvider = loaded
            bindAnalysis(loaded)
        }, ContextCompat.getMainExecutor(this))
    }

    private fun bindAnalysis(provider: ProcessCameraProvider) {
        val selector = CameraSelector.DEFAULT_FRONT_CAMERA
        val hasFrontCamera = try {
            provider.hasCamera(selector)
        } catch (e: Exception) {
            false
        }
        if (!hasFrontCamera) {
            // Nothing can be recognised without the front camera: say so and stop instead of idling forever.
            stopWithProblem(getString(R.string.protection_problem_no_front_camera))
            return
        }

        // One analysis use case (and its loaded models) is reused across screen-off/on cycles.
        val analysis = imageAnalysis ?: createAnalysis().also { imageAnalysis = it }
        try {
            // The recognition test screens call unbindAll() on the shared provider; binding again is harmless.
            provider.bindToLifecycle(lifecycleOwner, selector, analysis)
            stabilizer.reset()
        } catch (e: Exception) {
            // Another screen holds the camera for the moment; the next tick tries again.
        }
    }

    private fun createAnalysis(): ImageAnalysis {
        val executor = Executors.newSingleThreadExecutor()
        val recognition = RecognitionAnalyzer(this) { event -> mainHandler.post { onRecognitionEvent(event) } }
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .build()
        analysis.setAnalyzer(executor, recognition)
        analysisExecutor = executor
        analyzer = recognition
        return analysis
    }

    private fun unbindCamera() {
        val analysis = imageAnalysis ?: return
        try {
            cameraProvider?.unbind(analysis)
        } catch (e: Exception) {
            // Nothing to release.
        }
        stabilizer.reset()
    }

    /** Closes the native model sessions on the analysis thread itself, after any frame still being processed. */
    private fun releaseRecognition() {
        imageAnalysis?.clearAnalyzer()
        imageAnalysis = null
        val executor = analysisExecutor
        val active = analyzer
        if (executor != null) {
            if (active != null) executor.execute { active.close() }
            executor.shutdown()
        }
        analyzer = null
        analysisExecutor = null
    }

    // ---- frames ----

    private fun onRecognitionEvent(event: RecognitionEvent) {
        // A frame that was already in flight when the camera was released must not act.
        if (destroyed || ProtectionRuntime.state != MonitoringState.RUN) return
        when (event) {
            RecognitionEvent.LoadingModels -> Unit
            is RecognitionEvent.Frame -> {
                if (failureStreak.onSuccess()) {
                    // Processing works again: withdraw the warning and show the normal state text again.
                    ProtectionRuntime.problem = null
                    lastNotifiedState = null
                    refresh()
                }
                onFrame(event.frame)
            }
            is RecognitionEvent.Failure -> {
                if (event.kind == FailureKind.MODEL_UNAVAILABLE) {
                    // Without the models nothing can be recognised; say so instead of pretending to protect.
                    stopWithProblem(getString(R.string.protection_problem_models))
                } else if (failureStreak.onFailure()) {
                    // One bad frame is skipped, but many in a row mean protection is silently not working.
                    val message = getString(R.string.protection_problem_processing)
                    ProtectionRuntime.problem = message
                    showNotificationText(message)
                }
            }
        }
    }

    private fun onFrame(frame: RecognitionFrame) {
        reloadOwnerDataIfChanged()
        val owner = template ?: return
        val now = SystemClock.elapsedRealtime()
        val isOwner = isOwnerMatch(frame.embedding, owner, threshold)
        val confirmed = stabilizer.onFrame(isOwner, now).confirmed

        val decision = engine.evaluate(
            settings = settingsRepository.load(),
            minuteOfDay = currentMinuteOfDay(),
            adminActive = adminPolicy.isAdminActive(),
            ownerConfirmed = confirmed,
            nowMs = now,
        )
        if (decision != ProtectionDecision.LOCK) return

        engine.onLockAttempted(now)
        stabilizer.reset()
        when (screenLocker.lockNow()) {
            LockResult.LOCKED -> Unit // the screen turns off; the screen-off broadcast pauses the camera
            LockResult.ADMIN_NOT_ACTIVE -> refresh() // the permission is gone: this stops the service
            LockResult.FAILED -> Unit // the cooldown keeps a failing call from repeating every frame
        }
    }

    // ---- notification ----

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.protection_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun updateNotification(state: MonitoringState) {
        val text = when (state) {
            MonitoringState.RUN -> getString(R.string.protection_notif_running)
            MonitoringState.WAIT_OUTSIDE_WINDOW -> getString(R.string.protection_notif_wait_window)
            MonitoringState.WAIT_DEVICE_IDLE -> getString(R.string.protection_notif_wait_device)
            MonitoringState.STOP_SERVICE -> return
        }
        showNotificationText(text)
    }

    private fun showNotificationText(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, ProtectionService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lock)
            .setContentTitle(getString(R.string.protection_notif_title))
            .setContentText(text)
            .setContentIntent(openApp)
            .addAction(0, getString(R.string.protection_notif_stop), stop)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    // ---- shutdown ----

    override fun onDestroy() {
        destroyed = true
        mainHandler.removeCallbacksAndMessages(null)
        if (receiverRegistered) {
            try {
                unregisterReceiver(screenReceiver)
            } catch (e: IllegalArgumentException) {
                // Already unregistered.
            }
            receiverRegistered = false
        }
        unbindCamera()
        releaseRecognition()
        lifecycleOwner.moveTo(Lifecycle.State.DESTROYED)
        ProtectionRuntime.running = false
        ProtectionRuntime.state = null
        super.onDestroy()
    }

    /** CameraX needs a lifecycle to bind to; a service has none of its own, so this one follows the service's. */
    private class ServiceLifecycleOwner : LifecycleOwner {
        private val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry

        fun moveTo(state: Lifecycle.State) {
            registry.currentState = state
        }
    }

    companion object {
        private const val ACTION_STOP = "com.smartlock.app.action.STOP_PROTECTION"
        private const val CHANNEL_ID = "protection"
        private const val NOTIFICATION_ID = 1001
        private const val TICK_MS = 10_000L

        /** Failed frames in a row (about 5 s at 4 frames per second) before the user is told protection is not working. */
        private const val FAILURE_LIMIT = 20

        /** Call only while the app is on screen: Android 11+ refuses to start a camera service from the background. */
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, ProtectionService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ProtectionService::class.java))
        }
    }
}
