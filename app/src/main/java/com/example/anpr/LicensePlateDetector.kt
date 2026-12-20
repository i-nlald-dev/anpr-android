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

    companion object {
        // Все 12 букв российского стандарта имеют латинских двойников
        private val latinToCyrillic = mapOf(
            'A' to 'А', 'B' to 'В', 'E' to 'Е', 'K' to 'К', 'M' to 'М',
            'H' to 'Н', 'O' to 'О', 'P' to 'Р', 'C' to 'С', 'T' to 'Т',
            'X' to 'Х', 'Y' to 'У'
        )

        // Полный формат: Б 123 ББ 77|777
        private val plateFullRegex =
            Regex("""([АВЕКМНОРСТУХ])(\d{3})([АВЕКМНОРСТУХ]{2})(\d{2,3})""")

        // Без кода региона — если нижняя строка не попала в кадр
        private val plateNoRegionRegex =
            Regex("""([АВЕКМНОРСТУХ])(\d{3})([АВЕКМНОРСТУХ]{2})""")
    }

    /**
     * Нормализация частых OCR ошибок для российских номеров
     * Исправляет путаницу: 0↔О, 8↔В, 5↔Б, 1↔I, C↔С
     */
    private fun normalizePlateChars(text: String): String = buildString {
        for (ch in text) {
            val normalized = when (ch) {
                '0' -> 'О'
                '8' -> 'В'
                '5' -> 'Б'
                'C', 'c' -> 'С'
                'I', 'i' -> '1'
                else -> ch
            }
            append(normalized)
        }
    }

    /**
     * Detect license plates in an image
     * @param bitmap Input image
     * @return List of plate detections with text, region, and bounding box
     */
    suspend fun detectPlates(bitmap: Bitmap): List<PlateDetection> {
        return withContext(Dispatchers.IO) {
            try {
                // Scale bitmap to reduce memory and speed up OCR
                val scaledBitmap = scaleBitmap(bitmap, 1024)
                val image = InputImage.fromBitmap(scaledBitmap, 0)
                
                val text: Text? = suspendCoroutine { continuation ->
                    textRecognizer.process(image)
                        .addOnSuccessListener { result ->
                            continuation.resume(result)
                        }
                        .addOnFailureListener {
                            continuation.resume(null)
                        }
                }

                // ML Kit returns boxes in scaled-bitmap pixels; convert back
                // to the original bitmap coordinates MainActivity uses for frameWidth/Height.
                val boxScale = bitmap.width.toFloat() / scaledBitmap.width.toFloat()
                val plates = mutableListOf<PlateDetection>()
                
                if (text != null) {
                    // Collect all text lines with their bounding boxes
                    for (block in text.textBlocks) {
                        for (line in block.lines) {
                            val lineText = line.text.trim()
                            val scaledBox = line.boundingBox ?: continue
                            val box = RectF(
                                scaledBox.left * boxScale, scaledBox.top * boxScale,
                                scaledBox.right * boxScale, scaledBox.bottom * boxScale
                            )
                            
                            // Try to parse as plate
                            val parsed = extractPlateNumber(lineText)
                            if (parsed != null) {
                                val (plate, regionCode) = parsed
                                plates.add(
                                    PlateDetection(
                                        plateText = plate,
                                        regionName = RegionDecoder.extractRegion(regionCode),
                                        regionCode = regionCode,
                                        confidence = 0.8f,
                                        boundingBox = box // Original-bitmap coordinates
                                    )
                                )
                            }
                        }
                    }
                }
                
                plates.distinctBy { it.plateText }
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    /**
     * Normalize text from Latin to Cyrillic for Russian plates
     */
    private fun normalize(raw: String): String =
        raw.uppercase()
            .replace(" ", "")
            .map { latinToCyrillic[it] ?: it }
            .joinToString("")

    /**
     * Extract plate number and region from OCR text
     * @return pair (full plate number, region code) or null if not a valid plate
     */
    private fun extractPlateNumber(rawText: String): Pair<String, String?>? {
        val normalized = normalize(rawText)
        val corrected = normalizePlateChars(normalized)

        // Try full format with region code first
        plateFullRegex.find(corrected)?.let { m ->
            return "${m.groupValues[1]}${m.groupValues[2]}${m.groupValues[3]}${m.groupValues[4]}" to m.groupValues[4]
        }
        
        // Try without region code
        plateNoRegionRegex.find(corrected)?.let { m ->
            return "${m.groupValues[1]}${m.groupValues[2]}${m.groupValues[3]}" to null
        }
        
        return null
    }

    fun close() {
        textRecognizer.close()
    }
    
    /**
     * Scale bitmap to reduce size for faster OCR processing
     */
    private fun scaleBitmap(bitmap: Bitmap, maxSize: Int): Bitmap {
        val scale = if (bitmap.width > bitmap.height) {
            maxSize.toFloat() / bitmap.width
        } else {
            maxSize.toFloat() / bitmap.height
        }
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt(),
            (bitmap.height * scale).toInt(),
            false
        )
    }
}
