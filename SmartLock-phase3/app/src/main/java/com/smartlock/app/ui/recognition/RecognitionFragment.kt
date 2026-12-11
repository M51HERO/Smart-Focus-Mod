package com.smartlock.app.ui.recognition

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import com.smartlock.app.R
import com.smartlock.app.databinding.FragmentRecognitionBinding
import com.smartlock.app.recognition.AlignmentStatus
import com.smartlock.app.recognition.DetectionStatus
import com.smartlock.app.recognition.EnrollmentSession
import com.smartlock.app.recognition.FaceGate
import com.smartlock.app.recognition.FaceTemplate
import com.smartlock.app.recognition.MatchStabilizer
import com.smartlock.app.recognition.RecognitionFrame
import com.smartlock.app.protection.ProtectionRuntime
import com.smartlock.app.recognition.RecognitionModelInfo
import com.smartlock.app.recognition.onnx.FailureKind
import com.smartlock.app.recognition.onnx.RecognitionAnalyzer
import com.smartlock.app.recognition.onnx.RecognitionEvent
import com.smartlock.app.settings.RecognitionSettingsRepository
import com.smartlock.app.storage.TemplateStore
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Phase 2B test screen: registers the owner's face (a few embeddings, no photos) and shows live what the
 * pipeline sees: detection, alignment, recognition result, similarity value and processing time.
 * It NEVER locks the phone and never sends or saves images. All matching logic runs on the main thread;
 * only the heavy model work runs on the camera analysis thread.
 */
class RecognitionFragment : Fragment(R.layout.fragment_recognition) {

    private var _binding: FragmentRecognitionBinding? = null
    private val binding get() = _binding!!

    private val templateStore by lazy { TemplateStore(requireContext()) }
    private val settings by lazy { RecognitionSettingsRepository(requireContext()) }

    private var template: FaceTemplate? = null
    private var threshold = RecognitionSettingsRepository.DEFAULT_THRESHOLD
    private val stabilizer = MatchStabilizer()
    private var enrollment: EnrollmentSession? = null
    private var confirmedEvents = 0

    private var analysisExecutor: ExecutorService? = null
    private var analyzer: RecognitionAnalyzer? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var cameraStarted = false
    private var permissionPermanentlyDenied = false

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (_binding == null) return@registerForActivityResult
            if (granted) startCamera() else onPermissionDenied()
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentRecognitionBinding.bind(view)
        template = templateStore.load()
        threshold = settings.matchThreshold()

        binding.btnPermission.setOnClickListener {
            if (permissionPermanentlyDenied) openAppSettings()
            else permissionLauncher.launch(Manifest.permission.CAMERA)
        }
        binding.btnEnroll.setOnClickListener { if (enrollment == null) startEnrollment() else cancelEnrollment() }
        binding.btnDeleteFace.setOnClickListener { confirmDelete() }

        binding.enrollProgress.isIndeterminate = false
        binding.thresholdSlider.value = threshold
        binding.thresholdSlider.setLabelFormatter { formatScore(it) }
        binding.thresholdSlider.addOnChangeListener { _, value, fromUser ->
            if (fromUser) {
                threshold = value
                renderThreshold()
            }
        }
        binding.thresholdSlider.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) = Unit
            override fun onStopTrackingTouch(slider: Slider) {
                settings.setMatchThreshold(slider.value)
                ProtectionRuntime.notifyOwnerDataChanged() // a running protection service picks up the new threshold
            }
        })

        renderThreshold()
        renderEnrollmentControls()
        renderIdleReadout()
        binding.permissionGroup.isVisible = true
        binding.cameraGroup.isVisible = false
    }

    override fun onResume() {
        super.onResume()
        // Also covers coming back from the system settings after granting the permission there.
        if (hasCameraPermission()) startCamera()
    }

    override fun onDestroyView() {
        imageAnalysis?.clearAnalyzer()
        imageAnalysis = null
        // Close the native model sessions on the analysis thread itself, after any frame still being processed.
        val executor = analysisExecutor
        val activeAnalyzer = analyzer
        if (executor != null) {
            if (activeAnalyzer != null) executor.execute { activeAnalyzer.close() }
            executor.shutdown()
        }
        analyzer = null
        analysisExecutor = null
        cameraStarted = false
        enrollment = null
        _binding = null
        super.onDestroyView()
    }

    // ---- camera permission and setup (same flow as the Phase 2A check screen) ----

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    private fun onPermissionDenied() {
        permissionPermanentlyDenied = !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
        binding.tvPermissionDenied.isVisible = true
        binding.tvPermissionDenied.setText(
            if (permissionPermanentlyDenied) R.string.camera_permission_denied_permanent
            else R.string.camera_permission_denied
        )
        binding.btnPermission.setText(
            if (permissionPermanentlyDenied) R.string.open_app_settings else R.string.grant_camera_permission
        )
    }

    private fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", requireContext().packageName, null)
        }
        startActivity(intent)
    }

    private fun startCamera() {
        if (cameraStarted) return
        cameraStarted = true
        binding.permissionGroup.isVisible = false
        binding.cameraGroup.isVisible = true
        setHeadline(getString(R.string.face_check_starting), HeadlineStyle.NEUTRAL)

        val context = requireContext()
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            if (_binding == null) return@addListener
            val provider = try {
                providerFuture.get()
            } catch (e: Exception) {
                onCameraFailure(R.string.face_check_camera_error)
                return@addListener
            }
            bindCamera(provider)
        }, ContextCompat.getMainExecutor(context))
    }

    private fun bindCamera(provider: ProcessCameraProvider) {
        val selector = CameraSelector.DEFAULT_FRONT_CAMERA
        val hasFrontCamera = try {
            provider.hasCamera(selector)
        } catch (e: Exception) {
            false
        }
        if (!hasFrontCamera) {
            onCameraFailure(R.string.face_check_no_front_camera)
            return
        }

        val preview = Preview.Builder().build().also {
            it.setSurfaceProvider(binding.previewView.surfaceProvider)
        }

        val executor = Executors.newSingleThreadExecutor()
        val recognitionAnalyzer = RecognitionAnalyzer(requireContext()) { event -> postToMain(event) }
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .build()
        analysis.setAnalyzer(executor, recognitionAnalyzer)

        analysisExecutor = executor
        analyzer = recognitionAnalyzer
        imageAnalysis = analysis

        try {
            provider.unbindAll()
            // Bound to the view lifecycle: the camera stops by itself when this screen is left or the app is hidden.
            provider.bindToLifecycle(viewLifecycleOwner, selector, preview, analysis)
        } catch (e: Exception) {
            onCameraFailure(R.string.face_check_camera_error)
        }
    }

    private fun onCameraFailure(@StringRes message: Int) {
        cameraStarted = false
        if (_binding == null) return
        setHeadline(getString(message), HeadlineStyle.ERROR)
    }

    /** Called on the analysis thread; hands the event to the main thread, where all state lives. */
    private fun postToMain(event: RecognitionEvent) {
        val root = view ?: return
        root.post { if (_binding != null) onEvent(event) }
    }

    // ---- events ----

    private fun onEvent(event: RecognitionEvent) {
        when (event) {
            RecognitionEvent.LoadingModels ->
                setHeadline(getString(R.string.rec_loading_models), HeadlineStyle.NEUTRAL)
            is RecognitionEvent.Failure -> {
                val message = when (event.kind) {
                    FailureKind.MODEL_UNAVAILABLE -> getString(R.string.rec_model_error, event.detail)
                    FailureKind.PROCESSING -> getString(R.string.rec_processing_error, event.detail)
                }
                setHeadline(message, HeadlineStyle.ERROR)
            }
            is RecognitionEvent.Frame -> onFrame(event.frame)
        }
    }

    private fun onFrame(frame: RecognitionFrame) {
        renderDetection(frame)
        renderAlignment(frame)
        binding.tvTiming.text = getString(
            R.string.rec_timing,
            formatMs(frame.timings.detectMs),
            formatMs(frame.timings.alignMs),
            formatMs(frame.timings.embedMs),
            formatMs(frame.timings.totalMs),
        )

        val now = SystemClock.elapsedRealtime()
        val session = enrollment
        if (session != null) {
            onEnrollmentFrame(frame, session, now)
        } else {
            onTestFrame(frame, now)
        }
    }

    private fun onTestFrame(frame: RecognitionFrame, now: Long) {
        val owner = template
        val embedding = frame.embedding
        if (owner == null) {
            binding.tvRecognition.setText(R.string.rec_recognition_no_template)
            binding.tvSimilarity.setText(R.string.rec_similarity_none)
            setHeadline(getString(R.string.rec_ready), HeadlineStyle.NEUTRAL)
            return
        }
        if (embedding == null) {
            stabilizer.onFrame(isMatch = false, nowMs = now)
            binding.tvRecognition.setText(R.string.rec_recognition_waiting)
            binding.tvSimilarity.setText(R.string.rec_similarity_none)
            setHeadline(getString(R.string.rec_ready), HeadlineStyle.NEUTRAL)
            return
        }

        val similarity = owner.similarity(embedding)
        val result = stabilizer.onFrame(isMatch = similarity >= threshold, nowMs = now)
        if (result.event) confirmedEvents++
        binding.tvSimilarity.text = getString(R.string.rec_similarity, formatScore(similarity), formatScore(threshold))
        binding.tvEvents.text = getString(R.string.rec_events, confirmedEvents.toString())

        when {
            result.confirmed -> {
                binding.tvRecognition.text = getString(R.string.rec_recognition_match, REQUIRED_FRAMES.toString())
                setHeadline(getString(R.string.rec_headline_match), HeadlineStyle.GOOD)
            }
            result.consecutive > 0 -> {
                binding.tvRecognition.text = getString(
                    R.string.rec_recognition_probable, result.consecutive.toString(), REQUIRED_FRAMES.toString()
                )
                setHeadline(getString(R.string.rec_headline_probable), HeadlineStyle.NEUTRAL)
            }
            else -> {
                binding.tvRecognition.setText(R.string.rec_recognition_no_match)
                setHeadline(getString(R.string.rec_headline_no_match), HeadlineStyle.NEUTRAL)
            }
        }
    }

    // ---- enrollment ----

    private fun startEnrollment() {
        enrollment = EnrollmentSession(requiredSamples = ENROLL_SAMPLES, minConsistency = threshold)
        stabilizer.reset()
        renderEnrollmentControls()
        binding.tvRecognition.setText(R.string.rec_recognition_enrolling)
        binding.tvSimilarity.setText(R.string.rec_similarity_none)
        setHeadline(
            getString(R.string.enroll_prompt, "0", ENROLL_SAMPLES.toString()),
            HeadlineStyle.NEUTRAL,
        )
    }

    private fun cancelEnrollment() {
        enrollment = null
        renderEnrollmentControls()
        renderIdleReadout()
    }

    private fun onEnrollmentFrame(frame: RecognitionFrame, session: EnrollmentSession, now: Long) {
        binding.tvRecognition.setText(R.string.rec_recognition_enrolling)
        val embedding = frame.embedding
        val usable = embedding != null &&
            frame.detection == DetectionStatus.FACE_OK &&
            frame.alignment == AlignmentStatus.OK
        if (!usable || embedding == null) {
            setHeadline(prompt(session), HeadlineStyle.NEUTRAL)
            return
        }
        val yaw = frame.yawProxy
        if (yaw == null || yaw > FaceGate.ENROLL_MAX_YAW_PROXY) {
            setHeadline(getString(R.string.enroll_frontal), HeadlineStyle.NEUTRAL)
            return
        }

        when (session.offer(embedding, now)) {
            EnrollmentSession.Offer.ACCEPTED -> {
                binding.enrollProgress.setProgressCompat(session.count, true)
                if (session.isComplete) finishEnrollment(session) else setHeadline(prompt(session), HeadlineStyle.NEUTRAL)
            }
            EnrollmentSession.Offer.TOO_SOON -> setHeadline(prompt(session), HeadlineStyle.NEUTRAL)
            EnrollmentSession.Offer.INCONSISTENT ->
                setHeadline(getString(R.string.enroll_inconsistent), HeadlineStyle.ERROR)
            EnrollmentSession.Offer.ALREADY_COMPLETE -> Unit
        }
    }

    private fun finishEnrollment(session: EnrollmentSession) {
        enrollment = null
        try {
            val newTemplate = session.buildTemplate(RecognitionModelInfo.SFACE_MODEL_ID)
            templateStore.save(newTemplate)
            ProtectionRuntime.notifyOwnerDataChanged() // a running protection service switches to the new face
            template = newTemplate
            stabilizer.reset()
            confirmedEvents = 0
            binding.tvSimilarity.text = getString(
                R.string.rec_similarity_enroll, formatScore(newTemplate.weakestSampleSimilarity())
            )
            setHeadline(getString(R.string.enroll_done), HeadlineStyle.GOOD)
        } catch (e: Exception) {
            setHeadline(getString(R.string.enroll_save_failed), HeadlineStyle.ERROR)
        }
        renderEnrollmentControls()
    }

    private fun prompt(session: EnrollmentSession): String =
        getString(R.string.enroll_prompt, session.count.toString(), ENROLL_SAMPLES.toString())

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.delete_face_title)
            .setMessage(R.string.delete_face_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete_face_confirm) { _, _ ->
                if (_binding == null) return@setPositiveButton
                templateStore.delete()
                // A running protection service must stop using the deleted face (it stops and reports why).
                ProtectionRuntime.notifyOwnerDataChanged()
                template = null
                enrollment = null
                stabilizer.reset()
                confirmedEvents = 0
                renderEnrollmentControls()
                renderIdleReadout()
                setHeadline(getString(R.string.face_deleted), HeadlineStyle.NEUTRAL)
            }
            .show()
    }

    // ---- rendering ----

    private fun renderDetection(frame: RecognitionFrame) {
        val percent = frame.faceWidthPercent?.toString() ?: "—"
        binding.tvDetection.text = when (frame.detection) {
            DetectionStatus.NO_FACE -> getString(R.string.rec_detection_no_face)
            DetectionStatus.MULTIPLE_FACES -> getString(R.string.rec_detection_multiple, frame.faceCount.toString())
            DetectionStatus.TOO_SMALL -> getString(R.string.rec_detection_small, percent)
            DetectionStatus.PARTLY_OUT_OF_FRAME -> getString(R.string.rec_detection_out)
            DetectionStatus.FACE_OK -> getString(
                R.string.rec_detection_ok, percent, frame.yawProxy?.let { formatScore(it) } ?: "—"
            )
        }
    }

    private fun renderAlignment(frame: RecognitionFrame) {
        binding.tvAlignment.setText(
            when (frame.alignment) {
                AlignmentStatus.NOT_RUN -> R.string.rec_alignment_not_run
                AlignmentStatus.OK -> R.string.rec_alignment_ok
                AlignmentStatus.FAILED -> R.string.rec_alignment_failed
            }
        )
    }

    /** What the readout shows before the first frame, or after cancelling / deleting. */
    private fun renderIdleReadout() {
        binding.tvDetection.text = ""
        binding.tvAlignment.text = ""
        binding.tvTiming.text = ""
        binding.tvEvents.text = ""
        binding.tvSimilarity.setText(R.string.rec_similarity_none)
        binding.tvRecognition.setText(
            if (template == null) R.string.rec_recognition_no_template else R.string.rec_recognition_waiting
        )
    }

    private fun renderEnrollmentControls() {
        val enrolling = enrollment != null
        binding.enrollProgress.isVisible = enrolling
        binding.enrollProgress.max = ENROLL_SAMPLES
        binding.enrollProgress.setProgressCompat(0, false)
        binding.btnEnroll.setText(
            when {
                enrolling -> R.string.enroll_cancel
                template != null -> R.string.enroll_button_again
                else -> R.string.enroll_button
            }
        )
        binding.btnDeleteFace.isEnabled = template != null && !enrolling
    }

    private fun renderThreshold() {
        binding.tvThresholdLabel.text = getString(R.string.threshold_label, formatScore(threshold))
    }

    private enum class HeadlineStyle { NEUTRAL, GOOD, ERROR }

    private fun setHeadline(text: String, style: HeadlineStyle) {
        val (background, foreground) = when (style) {
            HeadlineStyle.GOOD -> Pair(
                com.google.android.material.R.attr.colorPrimaryContainer,
                com.google.android.material.R.attr.colorOnPrimaryContainer,
            )
            HeadlineStyle.ERROR -> Pair(
                com.google.android.material.R.attr.colorErrorContainer,
                com.google.android.material.R.attr.colorOnErrorContainer,
            )
            HeadlineStyle.NEUTRAL -> Pair(
                com.google.android.material.R.attr.colorSecondaryContainer,
                com.google.android.material.R.attr.colorOnSecondaryContainer,
            )
        }
        val textColor = MaterialColors.getColor(binding.root, foreground)
        binding.statusCard.setCardBackgroundColor(MaterialColors.getColor(binding.root, background))
        for (textView in listOf(
            binding.tvHeadline, binding.tvDetection, binding.tvAlignment, binding.tvRecognition,
            binding.tvSimilarity, binding.tvTiming, binding.tvEvents,
        )) {
            textView.setTextColor(textColor)
        }
        binding.tvHeadline.text = text
    }

    // Latin digits regardless of the phone's language, so the numbers can be compared and reported as they are.
    private fun formatScore(value: Float): String = String.format(Locale.ROOT, "%.3f", value)

    private fun formatMs(value: Float): String = String.format(Locale.ROOT, "%.0f", value)

    private companion object {
        const val ENROLL_SAMPLES = 5
        const val REQUIRED_FRAMES = 3
    }
}
