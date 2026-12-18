package com.example.anpr

import android.graphics.RectF

/**
 * Detection result container
 */
data class PlateDetection(
    val boundingBox: RectF,
    val plateText: String,
    val regionCode: String?,
    val regionName: String?,
    val confidence: Float
)
