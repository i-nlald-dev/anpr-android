package com.example.anpr

import android.graphics.Bitmap
import android.graphics.RectF
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * License plate recognition engine
 * Uses Google ML Kit on-device OCR + RegionDecoder for Russian plates
 */
class LicensePlateDetector(private val context: android.content.Context) {
    
    private val textRecognizer = TextRecognition.getClient(
        TextRecognizerOptions.Builder()
            .build()
    )
    
    /**
     * Detect license plates in an image
     * @param bitmap Input image
     * @return List of plate detections with text and region
     */
    suspend fun detectPlates(bitmap: Bitmap): List<PlateDetection> {
        return withContext(Dispatchers.IO) {
            try {
                val image = InputImage.fromBitmap(bitmap, 0)
                val text: Text = suspendCoroutine { continuation ->
                    textRecognizer.process(image)
                        .addOnSuccessListener { result ->
                            continuation.resume(result)
                        }
                        .addOnFailureListener { 
                            continuation.resume(TextResultEmpty())
                        }
                }
                
                // Extract all lines
                val rawTexts = text.textBlocks
                    .flatMap { block -> block.lines }
                    .map { it.text.trim() }
                
                // Filter for plate-like patterns
                val plates = rawTexts
                    .map { extractPlateNumber(it) }
                    .filterNotNull()
                    .distinct()
                
                plates.map { plate ->
                    PlateDetection(
                        boundingBox = RectF(0f, 0f, 1f, 1f),
                        plateText = plate,
                        region = RegionDecoder.extractRegion(plate),
                        confidence = 0.8f
                    )
                }
            } catch (e: Exception) {
                emptyList()
            }
        }
    }
    
    /**
     * Try to extract a plate number from arbitrary text
     */
    private fun extractPlateNumber(text: String): String? {
        val cleaned = text.uppercase().replace(" ", "")
        
        // Pattern: letter + 3 digits + 2 letters + 2-3 digit region code
        // Examples: A123BC77, B456DE99, X777OY17
        val pattern = Regex("""([АВЕКМНОРСТУХ])\d{3}([АВЕКМНОРСТУХ]{2})\s?(\d{2,3})""")
        val match = pattern.find(cleaned)
        
        if (match != null) {
            return "${match.groupValues[1]}${match.groupValues[2].take(3)}${match.groupValues[3]} ${match.groupValues[4]}"
                .replace("  ", " ")
        }
        
        // Fallback: if text has digits and looks plate-like
        if (cleaned.contains(Regex("\\d{3}")) && cleaned.matches(Regex(".*\\d{2,3}$"))) {
            return cleaned
        }
        
        return null
    }
    
    fun close() {
        textRecognizer.close()
    }
}

// Empty Text wrapper for failure case
private class TextResultEmpty : Text() {
    override val text: String = ""
    override val textBlocks: List<Text.Block> = emptyList()
}
