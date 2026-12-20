package com.example.anpr

import android.graphics.Bitmap
import android.graphics.RectF
import android.util.Log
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
 * Uses Google ML Kit on-device OCR + RegionDecoder for Russian plates.
 *
 * Decoding is positional (template L DDD LL DD[D]): a digit is never
 * rewritten to a letter and vice versa, so a correct reading like
 * К456МН99 is preserved instead of being corrupted by global
 * character replacement.
 */
class LicensePlateDetector(private val context: android.content.Context) {

    private val textRecognizer: TextRecognizer =
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    companion object {
        private const val TAG = "AnprDetector"

        // Plate letters (Cyrillic) -> accepted OCR glyphs.
        // First value = exact, rest = confusions (penalised).
        private val LETTER_MAP: Map<Char, List<Char>> = mapOf(
            'А' to listOf('А', 'A', '4'),
            'В' to listOf('В', 'B', '8'),
            'Е' to listOf('Е', 'E', '3'),
            'К' to listOf('К', 'K'),
            'М' to listOf('М', 'M'),
            'Н' to listOf('Н', 'H'),
            'О' to listOf('О', 'O', '0', 'Q'),
            'Р' to listOf('Р', 'P'),
            'С' to listOf('С', 'C', 'S'),
            'Т' to listOf('Т', 'T'),
            'У' to listOf('У', 'Y'),
            'Х' to listOf('Х', 'X')
        )

        // Digit -> accepted OCR glyphs (exact first).
        private val DIGIT_MAP: Map<Char, List<Char>> = mapOf(
            '0' to listOf('0', 'О', 'O'),
            '1' to listOf('1', 'I', 'l', '|'),
            '2' to listOf('2', 'Z'),
            '3' to listOf('3', 'З'),
            '4' to listOf('4', 'А'),
            '5' to listOf('5', 'S', 'Б'),
            '6' to listOf('6', 'б', 'b'),
            '7' to listOf('7'),
            '8' to listOf('8', 'В', 'B'),
            '9' to listOf('9', 'g')
        )

        private val MAX_CONFUSIONS = 2
        private const val MIN_AVG_SCORE = 0.6f
    }

    private data class RawLine(val text: String, val box: RectF, val confidence: Float)

    suspend fun detectPlates(bitmap: Bitmap): List<PlateDetection> {
        return withContext(Dispatchers.IO) {
            try {
                val scaledBitmap = scaleBitmap(bitmap, 1024)
                val image = InputImage.fromBitmap(scaledBitmap, 0)

                val text: Text? = suspendCoroutine { continuation ->
                    textRecognizer.process(image)
                        .addOnSuccessListener { continuation.resume(it) }
                        .addOnFailureListener { e ->
                            Log.w(TAG, "ML Kit OCR failed: ${e.message}")
                            continuation.resume(null)
                        }
                }
                if (text == null) return@withContext emptyList()

                // ML Kit boxes are in scaled-bitmap pixels; convert back to
                // original-bitmap coordinates (what MainActivity/overlay use).
                val boxScale = bitmap.width.toFloat() / scaledBitmap.width.toFloat()

                val lines = mutableListOf<RawLine>()
                for (block in text.textBlocks) {
                    for (line in block.lines) {
                        val raw = line.text.trim()
                        if (raw.isEmpty()) continue
                        val sb = line.boundingBox ?: continue
                        val box = RectF(
                            sb.left * boxScale, sb.top * boxScale,
                            sb.right * boxScale, sb.bottom * boxScale
                        )
                        // ML Kit may report 0f confidence when unavailable.
                        val conf = if (line.confidence > 0f) line.confidence else 0.8f
                        Log.d(TAG, "OCR line=\"$raw\" conf=$conf box=$box")
                        lines += RawLine(raw, box, conf)
                    }
                }

                val candidates = mutableListOf<Candidate>()
                for (line in lines) {
                    decode(line.text, line.box, line.confidence)?.let { candidates += it }
                }
                // OCR often splits a plate across two lines: try adjacent
                // concatenations in reading order (top-to-bottom, left-to-right).
                val sorted = lines.sortedWith(compareBy<RawLine>({ it.box.top }, { it.box.left }))
                for (i in sorted.indices) {
                    for (j in i + 1 until minOf(i + 3, sorted.size)) {
                        val (a, b) = sorted[i] to sorted[j]
                        if (a.box.top - b.box.bottom > 0.6f * (a.box.height() + b.box.height())) continue
                        val union = RectF(
                            minOf(a.box.left, b.box.left), minOf(a.box.top, b.box.top),
                            maxOf(a.box.right, b.box.right), maxOf(a.box.bottom, b.box.bottom)
                        )
                        decode(a.text + b.text, union, (a.confidence + b.confidence) / 2f)
                            ?.let { candidates += it }
                    }
                }

                candidates
                    .groupBy { it.detection.plateText }
                    .values
                    .map { group -> group.maxByOrNull { it.detection.confidence }!! }
                    .sortedByDescending { it.detection.confidence }
                    .map { it.detection }
            } catch (e: Exception) {
                Log.e(TAG, "detectPlates failed", e)
                emptyList()
            }
        }
    }

    private data class Candidate(val detection: PlateDetection, val score: Float)

    /**
     * Positional fuzzy decode of one raw string. Scans windows of length 7
     * (no region) and 8 (with region) over the alphanumeric stream and
     * returns the best-scoring valid plate, or null if every window needs
     * more than [MAX_CONFUSIONS] confusions / falls below [MIN_AVG_SCORE].
     */
    private fun decode(raw: String, box: RectF, confidence: Float): Candidate? {
        val stream = raw.uppercase()
            .filter { it.isLetterOrDigit() }
            .toList()
        var best: Candidate? = null
        for (len in listOf(8, 7)) {
            for (start in 0..stream.size - len) {
                val window = stream.subList(start, start + len)
                var score = 0f
                var confusions = 0
                val out = CharArray(len)
                var ok = true
                for ((pos, ch) in window.withIndex()) {
                    val isLetterPos = pos == 0 || pos == 4 || pos == 5
                    val decoded: Char? = if (isLetterPos) {
                        decodeLetter(ch)
                    } else {
                        decodeDigit(ch)
                    }
                    if (decoded == null) { ok = false; break }
                    val exact = if (isLetterPos) LETTER_MAP[decoded]?.first() == ch
                        else DIGIT_MAP[decoded]?.first() == ch
                    if (!exact) confusions++
                    score += if (exact) 1f else 0.6f
                    out[pos] = decoded
                }
                if (!ok || confusions > MAX_CONFUSIONS) continue
                if (score / len < MIN_AVG_SCORE) continue
                val regionCode = if (len == 8) out.slice(6..7).joinToString("") else null
                // A 3-digit region must be a known one; otherwise it's noise.
                if (regionCode != null && RegionDecoder.extractRegion(regionCode) == null) continue
                val plate = String(out)
                val candidate = Candidate(
                    PlateDetection(
                        plateText = plate,
                        regionName = RegionDecoder.extractRegion(regionCode),
                        regionCode = regionCode,
                        confidence = confidence,
                        boundingBox = box
                    ),
                    score
                )
                if (best == null || candidate.score > best.score) best = candidate
            }
        }
        return best
    }

    private fun decodeLetter(ch: Char): Char? =
        LETTER_MAP.entries.firstOrNull { ch in it.value }?.key

    private fun decodeDigit(ch: Char): Char? =
        DIGIT_MAP.entries.firstOrNull { ch in it.value }?.key

    fun close() {
        textRecognizer.close()
    }

    /** Downscale only (never upscale a small frame); bilinear, not nearest-neighbour. */
    private fun scaleBitmap(bitmap: Bitmap, maxSize: Int): Bitmap {
        if (bitmap.width <= maxSize && bitmap.height <= maxSize) return bitmap
        val scale = maxSize.toFloat() / maxOf(bitmap.width, bitmap.height)
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt(),
            (bitmap.height * scale).toInt(),
            true
        )
    }
}
