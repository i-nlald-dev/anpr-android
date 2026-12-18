// Camera processor for real-time video analysis with OpenCV

package com.example.anpr

import android.graphics.Bitmap
import android.graphics.ImageFormat
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.opencv.android.OpenCVLoader
import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import java.nio.ByteBuffer

/**
 * Processes camera frames for real-time license plate detection
 */
class CameraProcessor(private val plateDetector: LicensePlateDetector) {
    
    private var isProcessing = false
    
    init {
        if (!OpenCVLoader.initLocal()) {
            throw RuntimeException("OpenCV initialization failed")
        }
    }
    
    /**
     * Process an image frame and detect license plates
     */
    suspend fun processFrame(bitmap: Bitmap): List<DetectionResult> {
        return withContext(Dispatchers.Default) {
            try {
                // Convert Bitmap to Mat
                val mat = bitmapToMat(bitmap)
                
                // Preprocess with OpenCV
                val processed = preprocessImage(mat)
                
                // Convert back to Bitmap for TFLite
                val processedBitmap = matToBitmap(processed)
                
                // Run detection
                val results = plateDetector.detectPlates(processedBitmap)
                
                // Cleanup
                mat.release()
                processed.release()
                
                results
            } catch (e: Exception) {
                emptyList()
            }
        }
    }
    
    /**
     * Preprocess image using OpenCV for better plate detection
     */
    private fun preprocessImage(mat: Mat): Mat {
        val gray = Mat()
        val edges = Mat()
        val contours = MatOfPoint()
        
        // Convert to grayscale
        Imgproc.cvtColor(mat, gray, Imgproc.COLOR_BGR2GRAY)
        
        // Apply Gaussian blur to reduce noise
        Imgproc.GaussianBlur(gray, gray, Size(5.0, 5.0), 0)
        
        // Edge detection
        Imgproc.Canny(gray, edges, 50.0, 150.0)
        
        // Find contours (potential license plates)
        Imgproc.findContours(edges, contours, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
        
        // Filter contours by aspect ratio (license plates are typically rectangular)
        val plateContours = contours.filter { contour ->
            val rect = Imgproc.boundingRect(contour)
            val aspectRatio = rect.width.toDouble() / rect.height
            aspectRatio in 2.5..6.0 // License plates are typically 3:1 to 5:1 ratio
        }
        
        // Draw detected plates on original image (for debugging)
        for (contour in plateContours) {
            val rect = Imgproc.boundingRect(contour)
            Imgproc.rectangle(mat, rect.tl(), rect.br(), Scalar(0.0, 255.0, 0.0), 3.0)
        }
        
        contours.release()
        gray.release()
        edges.release()
        
        return mat
    }
    
    private fun bitmapToMat(bitmap: Bitmap): Mat {
        val width = bitmap.width
        val height = bitmap.height
        val mat = Mat(height, width, CvType.CV_8UC4)
        
        bitmap.getPixels(
            IntArray(width * height),
            0, width,
            0, 0, width, height
        ).let { pixels ->
            mat.put(0, 0, pixels)
        }
        
        return mat
    }
    
    private fun matToBitmap(mat: Mat): Bitmap {
        // Convert back to Bitmap using OpenCV Android SDK
        val utils = org.opencv.android.Utils
        val bitmap = Bitmap.createBitmap(mat.width(), mat.height(), Bitmap.Config.ARGB_8888)
        utils.matToBitmap(mat, bitmap)
        return bitmap
    }
    
    fun cleanup() {
        isProcessing = false
    }
}