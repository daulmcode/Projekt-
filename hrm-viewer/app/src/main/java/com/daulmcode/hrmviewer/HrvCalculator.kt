package com.daulmcode.hrmviewer

object HrvCalculator {

    fun rmssd(rrIntervals: List<Int>): Double? {
        if (rrIntervals.size < MIN_INTERVALS) return null
        var sum = 0.0
        var count = 0
        for (i in 1 until rrIntervals.size) {
            val diff = (rrIntervals[i] - rrIntervals[i - 1]).toDouble()
            sum += diff * diff
            count++
        }
        return if (count > 0) Math.sqrt(sum / count) else null
    }

    private const val MIN_INTERVALS = 10
}
