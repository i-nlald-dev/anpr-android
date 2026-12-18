package com.example.anpr

import android.graphics.Bitmap
import android.graphics.RectF
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * License plate recognition engine
 * Uses Google ML Kit on-device OCR + RegionDecoder for Russian plates
 */
class LicensePlateDetector(private val context: android.content.Context) {

    private val textRecognizer: TextRecognizer =
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    /**
     * Detect license plates in an image
     * @param bitmap Input image
     * @return List of plate detections with text and region
     */
    suspend fun detectPlates(bitmap: Bitmap): List<PlateDetection> {
        return withContext(Dispatchers.IO) {
            try {
                val image = InputImage.fromBitmap(bitmap, 0)
                val text: Text? = suspendCoroutine { continuation ->
                    textRecognizer.process(image)
                        .addOnSuccessListener { result ->
                            continuation.resume(result)
                        }
                        .addOnFailureListener {
                            continuation.resume(null)
                        }
                }

                val rawTexts: List<String> = if (text != null) {
                    text.textBlocks
                        .flatMap { block -> block.lines }
                        .map { it.text.trim() }
                } else {
                    emptyList()
                }

                // Filter for plate-like patterns and split main/region part
                val plates = rawTexts
                    .mapNotNull { parsePlate(it) }
                    .distinct()

                plates.map { (main, regionCode) ->
                    PlateDetection(
                        boundingBox = RectF(0f, 0f, 1f, 1f),
                        plateText = main,
                        region = RegionDecoder.extractRegion(regionCode),
                        confidence = 0.8f
                    )
                }
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    /**
     * Parse plate text and extract main part + region code
     * Format: [LETTERS][DIGITS][LETTERS] [REGION_CODE]
     * Examples: X777ЕР 99, A123ВС 77, B456DE 199
     */
    private fun parsePlate(text: String): Pair<String, String>? {
        val cleaned = text.uppercase().replace(" ", "")
        
        // Pattern 1: Letter + 3 digits + 2 letters + optional space + 2-3 digit region code
        // Examples: X777ЕР 99, A123ВС 77, B456DE 199
        val pattern1 = Regex("""([АВЕКМНОРСТУХ])\d{3}([АВЕКМНОРСТУХ]{2})(?:\s?(\d{2,3}))?""")
        val match1 = pattern1.find(cleaned)
        
        if (match1 != null) {
            val main = "${match1.groupValues[1]}${match1.groupValues[2]}"
            val regionCode = match1.groupValues[3]
            
            if (regionCode.isNotEmpty()) {
                return Pair(main, regionCode)
            }
        }
        
        // Pattern 2: If no space, try to find region code at the end
        // Examples: X777ЕР99, A123ВС77, B456DE199
        val pattern2 = Regex("""([АВЕКМНОРСТУХ])\d{3}([АВЕКМНОРСТУХ]{2})(\d{2,3})$""")
        val match2 = pattern2.find(cleaned)
        
        if (match2 != null) {
            val main = "${match2.groupValues[1]}${match2.groupValues[2]}"
            val regionCode = match2.groupValues[3]
            
            return Pair(main, regionCode)
        }
        
        // Pattern 3: Fallback - just extract digits for region
        val digitsOnly = cleaned.filter { it.isDigit() }
        if (digitsOnly.length >= 2 && digitsOnly.length <= 3) {
            val main = cleaned.takeWhile { !it.isDigit() }
            val regionCode = digitsOnly
            
            if (main.isNotEmpty() && regionCode.isNotEmpty()) {
                return Pair(main, regionCode)
            }
        }
        
        return null
    }

    fun close() {
        textRecognizer.close()
    }
}
