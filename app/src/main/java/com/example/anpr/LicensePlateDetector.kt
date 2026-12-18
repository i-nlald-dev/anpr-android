// License Plate Detection using TFLite and OpenCV preprocessing

package com.example.anpr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.support.common.FileUtil
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * License plate detection engine using TensorFlow Lite
 */
class LicensePlateDetector(private val context: Context) {
    
    private lateinit var interpreter: Interpreter
    private var inputTensorShape = intArrayOf(1, 640, 640, 3)
    
    init {
        initializeModel()
    }
    
    private fun initializeModel() {
        try {
            val model = FileUtil.loadMappedFile(context, "model.tflite")
            interpreter = Interpreter(model)
            
            // Get input/output shapes
            val inputShape = interpreter.getInputTensor(0).shape()
            inputTensorShape = inputShape
            
        } catch (e: Exception) {
            throw RuntimeException("Failed to initialize TFLite model", e)
        }
    }
    
    /**
     * Detect license plates in an image
     * @param bitmap Input image
     * @return List of detection results with bounding boxes and recognized text
     */
    fun detectPlates(bitmap: Bitmap): List<DetectionResult> {
        // Preprocess image
        val inputBuffer = preprocessImage(bitmap)
        
        // Prepare output buffers
        val outputBuffer = createOutputBuffer(inputTensorShape)
        
        // Run inference
        val inputShape = intArrayOf(1, 640, 640, 3)
        interpreter.run(inputBuffer, outputBuffer)
        
        // Parse results
        return parseDetectionResults(outputBuffer)
    }
    
    private fun preprocessImage(bitmap: Bitmap): ByteBuffer {
        // Resize and normalize
        val resizedBitmap = Bitmap.createScaledBitmap(bitmap, 640, 640, true)
        
        // Convert to ByteBuffer (RGB format)
        val inputBuffer = ByteBuffer.allocateDirect(
            Bitmap.ByteCount * 3
        ).order(ByteOrder.nativeOrder())
        
        // Extract pixels and convert to float [0, 1]
        val intValues = IntArray(resizedBitmap.width * resizedBitmap.height)
        resizedBitmap.getPixels(intValues, 0, resizedBitmap.width, 0, 0, resizedBitmap.width, resizedBitmap.height)
        
        var pixelIdx = 0
        var byteIdx = 0
        
        for (i in intValues) {
            val r = ((i shr 16) and 0xFF) / 255.0f
            val g = ((i shr 8) and 0xFF) / 255.0f
            val b = (i and 0xFF) / 255.0f
            
            inputBuffer.putFloat(r)
            inputBuffer.putFloat(g)
            inputBuffer.putFloat(b)
        }
        
        return inputBuffer
    }
    
    private fun createOutputBuffer(shape: IntArray): ByteBuffer {
        val byteCount = shape.product() * 4 // Assuming float32 output
        return ByteBuffer.allocateDirect(byteCount).order(ByteOrder.nativeOrder())
    }
    
    private fun parseDetectionResults(outputBuffer: ByteBuffer): List<DetectionResult> {
        val results = mutableListOf<DetectionResult>()
        
        // Parse YOLO-style output (assuming anchor-free format)
        // Format: [bbox_x, bbox_y, bbox_w, bbox_h, confidence, class_probs...]
        
        val outputArray = FloatArray(outputBuffer.limit() / 4)
        outputBuffer.rewind()
        outputBuffer.asFloatBuffer().get(outputArray)
        
        // Filter and parse detections
        for (i in outputArray.indices step NUM_CLASSES_PER_DETECTION) {
            val confidence = outputArray[i + 4]
            
            if (confidence > CONFIDENCE_THRESHOLD) {
                val bbox = RectF(
                    outputArray[i],     // x_min
                    outputArray[i + 1], // y_min
                    outputArray[i] + outputArray[i + 2], // x_max
                    outputArray[i + 1] + outputArray[i + 3] // y_max
                )
                
                // Additional OCR/recognition step would go here
                results.add(DetectionResult(bbox, "A123BC", confidence))
            }
        }
        
        return results
    }
    
    fun close() {
        if (::interpreter.isInitialized) {
            interpreter.close()
        }
    }
}

/**
 * Detection result container
 */
data class DetectionResult(
    val boundingBox: RectF,
    val text: String,
    val confidence: Float
)

// Constants
const val NUM_CLASSES_PER_DETECTION = 85
const val CONFIDENCE_THRESHOLD = 0.5f