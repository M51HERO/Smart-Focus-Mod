package com.smartlock.app.ui.facecheck

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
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
import com.smartlock.app.R
import com.smartlock.app.databinding.FragmentFaceCheckBinding
import com.smartlock.app.face.FaceFrameAnalyzer
import com.smartlock.app.face.FaceFrameResult
import com.smartlock.app.face.FaceGuidance
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Phase 2A: front-camera preview + live face detection with guidance.
 * It checks that the camera works and that exactly one usable face is visible.
 * It does NOT register or recognise anyone yet, and it never saves or sends images.
 */
class FaceCheckFragment : Fragment(R.layout.fragment_face_check) {

    private var _binding: FragmentFaceCheckBinding? = null
    private val binding get() = _binding!!

    private var analysisExecutor: ExecutorService? = null
    private var analyzer: FaceFrameAnalyzer? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var cameraStarted = false
    private var permissionPermanentlyDenied = false

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (_binding == null) return@registerForActivityResult
            if (granted) startCamera() else onPermissionDenied()
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentFaceCheckBinding.bind(view)
        binding.btnPermission.setOnClickListener {
            if (permissionPermanentlyDenied) {
                openAppSettings()
            } else {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
        showPermissionState()
    }

    override fun onResume() {
        super.onResume()
        // Also covers coming back from the system settings after granting the permission there.
        if (hasCameraPermission()) startCamera()
    }

    override fun onDestroyView() {
        imageAnalysis?.clearAnalyzer()
        imageAnalysis = null
        analyzer?.close()
        analyzer = null
        analysisExecutor?.shutdown()
        analysisExecutor = null
        cameraStarted = false
        _binding = null
        super.onDestroyView()
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    private fun showPermissionState() {
        binding.permissionGroup.isVisible = true
        binding.cameraGroup.isVisible = false
    }

    private fun showCameraState() {
        binding.permissionGroup.isVisible = false
        binding.cameraGroup.isVisible = true
    }

    private fun onPermissionDenied() {
        // After a denial, "no rationale" means the system will not ask again: send the user to settings.
        permissionPermanentlyDenied = !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
        binding.tvPermissionDenied.isVisible = true
        binding.tvPermissionDenied.setText(
            if (permissionPermanentlyDenied) R.string.camera_permission_denied_permanent
            else R.string.camera_permission_denied
        )
        binding.btnPermission.setText(
            if (permissionPermanentlyDenied) R.string.open_app_settings
            else R.string.grant_camera_permission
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
        showCameraState()
        setGuidance(R.string.face_check_starting, GuidanceStyle.NEUTRAL)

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
        val faceAnalyzer = FaceFrameAnalyzer(
            onResult = ::onFrameResult,
            onError = { onAnalysisError() },
        )
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .build()
        analysis.setAnalyzer(executor, faceAnalyzer)

        analysisExecutor = executor
        analyzer = faceAnalyzer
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
        setGuidance(message, GuidanceStyle.ERROR)
        binding.tvDebug.text = ""
    }

    private fun onFrameResult(result: FaceFrameResult) {
        if (_binding == null) return
        val style = if (result.guidance == FaceGuidance.GOOD) GuidanceStyle.GOOD else GuidanceStyle.NEUTRAL
        setGuidance(result.guidance.messageRes(), style)
        val size = result.faceWidthPercent?.let { "$it%" } ?: "—"
        binding.tvDebug.text = getString(R.string.face_check_debug, result.faceCount, size)
    }

    private fun onAnalysisError() {
        if (_binding == null) return
        setGuidance(R.string.face_check_detect_error, GuidanceStyle.ERROR)
    }

    private enum class GuidanceStyle { NEUTRAL, GOOD, ERROR }

    private fun setGuidance(@StringRes message: Int, style: GuidanceStyle) {
        val (background, foreground) = when (style) {
            GuidanceStyle.GOOD -> Pair(
                com.google.android.material.R.attr.colorPrimaryContainer,
                com.google.android.material.R.attr.colorOnPrimaryContainer,
            )
            GuidanceStyle.ERROR -> Pair(
                com.google.android.material.R.attr.colorErrorContainer,
                com.google.android.material.R.attr.colorOnErrorContainer,
            )
            GuidanceStyle.NEUTRAL -> Pair(
                com.google.android.material.R.attr.colorSecondaryContainer,
                com.google.android.material.R.attr.colorOnSecondaryContainer,
            )
        }
        val textColor = MaterialColors.getColor(binding.root, foreground)
        binding.guidanceCard.setCardBackgroundColor(MaterialColors.getColor(binding.root, background))
        binding.tvGuidance.setText(message)
        binding.tvGuidance.setTextColor(textColor)
        binding.tvDebug.setTextColor(textColor)
    }

    @StringRes
    private fun FaceGuidance.messageRes(): Int = when (this) {
        FaceGuidance.NO_FACE -> R.string.guidance_no_face
        FaceGuidance.MULTIPLE_FACES -> R.string.guidance_multiple_faces
        FaceGuidance.TOO_FAR -> R.string.guidance_too_far
        FaceGuidance.TOO_CLOSE -> R.string.guidance_too_close
        FaceGuidance.NOT_CENTERED -> R.string.guidance_not_centered
        FaceGuidance.NOT_FRONTAL -> R.string.guidance_not_frontal
        FaceGuidance.GOOD -> R.string.guidance_good
    }
}
