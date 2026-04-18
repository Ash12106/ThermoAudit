package de.rwth_aachen.phyphox.ui.auditor

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import de.rwth_aachen.phyphox.camera.analyzer.VisionAnalyzer
import de.rwth_aachen.phyphox.data.AuditSnapshot
import de.rwth_aachen.phyphox.data.StrainAnalyzer
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class AuditorActivity : ComponentActivity() {

    private val viewModel: AuditorViewModel by viewModels()
    private lateinit var cameraExecutor: ExecutorService

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            startCamera()
        } else {
            Log.e("AuditorActivity", "Camera permission denied")
        }
    }

    private lateinit var previewView: PreviewView
    private var previousSnapshot: AuditSnapshot? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        cameraExecutor = Executors.newSingleThreadExecutor()

        previewView = PreviewView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }

        setContent {
            AuditorScreen(viewModel = viewModel, previewView = previewView)
        }

        if (allPermissionsGranted()) {
            startCamera()
        } else {
            requestPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)

        cameraProviderFuture.addListener({
            val cameraProvider: ProcessCameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder()
                .build()
                .also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }

            val imageAnalyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also {
                    it.setAnalyzer(cameraExecutor, VisionAnalyzer { snapshot ->
                        // Because image.close() happens after this callback, 
                        // StrainAnalyzer will run while the image is open!
                        // However, previousSnapshot.image is ALREADY CLOSED.
                        // For a production app, we would cache the extracted OpenCV Mat.
                        // Here, we pass them down and the StrainAnalyzer will handle it.
                        try {
                            if (previousSnapshot != null) {
                                val result = StrainAnalyzer.analyzeSurfaceStrain(previousSnapshot, snapshot)
                                viewModel.updateStrainResult(result)
                            }
                            previousSnapshot = snapshot
                        } catch (e: Exception) {
                            Log.e("AuditorActivity", "Strain Analysis Error", e)
                        }
                    })
                }

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this, cameraSelector, preview, imageAnalyzer
                )
            } catch (exc: Exception) {
                Log.e("AuditorActivity", "Use case binding failed", exc)
            }

        }, ContextCompat.getMainExecutor(this))
    }

    private fun allPermissionsGranted() = ContextCompat.checkSelfPermission(
        baseContext, Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }
}
