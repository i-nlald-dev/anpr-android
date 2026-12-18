package com.example.anpr

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    
    private lateinit var previewView: PreviewView
    private lateinit var overlayView: PlateOverlayView
    private lateinit var cameraExecutor: ExecutorService
    private lateinit var plateDetector: LicensePlateDetector
    
    // CameraX components
    private var imageCapture: ImageCapture? = null
    private var cameraProvider: ProcessCameraProvider? = null
    
    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            startCamera()
        } else {
            Toast.makeText(this, "Camera permission required", Toast.LENGTH_SHORT).show()
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        // Initialize detector
        plateDetector = LicensePlateDetector(this)
        
        setupUI()
        checkPermissionsAndStartCamera()
    }
    
    private fun setupUI() {
        previewView = findViewById(R.id.cameraPreview)
        overlayView = findViewById(R.id.plateOverlay)
        val captureButton = findViewById<Button>(R.id.captureButton)
        val plateNumberText = findViewById<TextView>(R.id.plateNumberText)
        val regionText = findViewById<TextView>(R.id.regionText)
        
        captureButton.setOnClickListener {
            captureImageForDetection()
        }
    }
    
    private fun checkPermissionsAndStartCamera() {
        when {
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED -> {
                startCamera()
            }
            else -> {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }
    
    private fun startCamera() {
        cameraExecutor = Executors.newSingleThreadExecutor()
        
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            cameraProvider = cameraProviderFuture.get()
            
            // Preview use case
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            
            // Image capture use case
            imageCapture = ImageCapture.Builder().build()
            
            // Bind lifecycle
            try {
                cameraProvider?.unbindAll()
                val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
                
                cameraProvider?.bindToLifecycle(
                    this,
                    cameraSelector,
                    preview,
                    imageCapture
                )
            } catch (exc: Exception) {
                Toast.makeText(this, "Camera setup failed: ${exc.message}", Toast.LENGTH_SHORT).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }
    
    private fun captureImageForDetection() {
        val imageCapture = imageCapture ?: return
        
        val executor = ContextCompat.getMainExecutor(this)
        val outputFileOptions = ImageCapture.OutputFileOptions.Builder(
            java.io.File(cacheDir, "capture.jpg")
        ).build()
        
        imageCapture.takePicture(
            outputFileOptions,
            executor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onError(exc: ImageCaptureException) {
                    Toast.makeText(this@MainActivity, "Capture failed", Toast.LENGTH_SHORT).show()
                }
                
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    // Load bitmap and process
                    val uri = outputFileResults.savedUri ?: android.net.Uri.fromFile(
                        java.io.File(cacheDir, "capture.jpg")
                    )
                    val bitmap = getBitmapFromUri(uri)
                    processImageForPlates(bitmap)
                }
            }
        )
    }
    
    private fun getBitmapFromUri(uri: android.net.Uri): Bitmap {
        return android.provider.MediaStore.Images.Media.getBitmap(contentResolver, uri)
    }
    
    private fun processImageForPlates(bitmap: Bitmap) {
        CoroutineScope(Dispatchers.Default).launch {
            val results = plateDetector.detectPlates(bitmap)
            
            withContext(Dispatchers.Main) {
                showResults(results)
                
                // Update overlay with detections
                overlayView.frameWidth = bitmap.width
                overlayView.frameHeight = bitmap.height
                overlayView.frameRotation = 0  // Assume portrait mode
                overlayView.setDetections(results)
            }
        }
    }
    
    private fun showResults(results: List<PlateDetection>) {
        val plateNumberText = findViewById<TextView>(R.id.plateNumberText)
        val regionText = findViewById<TextView>(R.id.regionText)
        
        if (results.isEmpty()) {
            plateNumberText.text = ""
            regionText.text = "No plates detected"
        } else {
            // Show first plate (or combine multiple)
            val plate = results.first()
            plateNumberText.text = plate.plateText
            regionText.text = plate.regionName ?: "Unknown region"
        }
    }
}
