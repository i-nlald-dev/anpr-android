package com.example.anpr

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.max

/**
 * Custom view to draw detection overlays on camera preview
 */
class PlateOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = Color.argb(255, 0, 220, 80)   // Green border
        strokeCap = Paint.Cap.ROUND
    }
    
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.GREEN
        textSize = 42f
        isFakeBoldText = true
    }
    
    private val rect = RectF()

    /** Detection results in frame coordinates */
    private var detections: List<PlateDetection> = emptyList()

    /** Frame dimensions before rotation */
    var frameWidth: Int = 0
    var frameHeight: Int = 0
    
    /** Frame rotation: 0, 90, 180, 270 */
    var frameRotation: Int = 0

    fun setDetections(list: List<PlateDetection>) {
        detections = list
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (frameWidth == 0 || frameHeight == 0) return

        for (d in detections) {
            mapToView(d.boundingBox, rect)
            canvas.drawRoundRect(rect, 16f, 16f, paint)
            // Draw plate text above the box
            canvas.drawText(
                d.plateText,
                rect.left,
                (rect.top - 14f).coerceAtLeast(textPaint.textSize),
                textPaint
            )
        }
    }

    /**
     * Map bounding box from frame coordinates to view coordinates
     * accounting for rotation and preview scaling
     */
    private fun mapToView(source: RectF, out: RectF) {
        val rotated = when (frameRotation) {
            90 -> RectF(
                source.top,
                frameWidth - source.right,
                source.bottom,
                frameWidth - source.left
            )
            180 -> RectF(
                frameWidth - source.right, frameHeight - source.bottom,
                frameWidth - source.left, frameHeight - source.top
            )
            270 -> RectF(
                frameHeight - source.bottom, source.left,
                frameHeight - source.top, source.right
            )
            else -> RectF(source)
        }
        
        // Rotated frame dimensions (not the box!): after 90/270 they swap.
        val rw = if (frameRotation == 90 || frameRotation == 270) frameHeight.toFloat() else frameWidth.toFloat()
        val rh = if (frameRotation == 90 || frameRotation == 270) frameWidth.toFloat() else frameHeight.toFloat()

        // PreviewView with FILL_CENTER scales frame to fill view with cropping
        val scaleX = width.toFloat() / rw
        val scaleY = height.toFloat() / rh
        val scale = maxOf(scaleX, scaleY)
        val dx = (width - rw * scale) / 2f
        val dy = (height - rh * scale) / 2f

        out.set(
            rotated.left * scale + dx,
            rotated.top * scale + dy,
            rotated.right * scale + dx,
            rotated.bottom * scale + dy
        )
    }
}
