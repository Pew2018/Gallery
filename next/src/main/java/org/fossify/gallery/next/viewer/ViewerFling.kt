package org.fossify.gallery.next.viewer

import kotlin.math.abs

fun flingDurationMs(velocityPxPerSec: Float): Float = abs(velocityPxPerSec) * 0.25f

fun flingDistancePx(velocityPxPerSec: Float): Float = abs(velocityPxPerSec) * 0.25f
