package com.example.anpr

import android.graphics.RectF

/**
 * Detection result container with real bounding box coordinates
 */
data class PlateDetection(
    val plateText: String,
    val regionName: String?,
    val regionCode: String?,
    val confidence: Float,
    val boundingBox: RectF  // Real pixel coordinates from ML Kit
)
