package com.ajstudio.pomodecklauncher.domain

/** The numbers behind the usage charts, kept apart from drawing so they can be tested. */
object ChartMath {
    /** Scales to the largest value shown, so a quiet day does not look empty. A non-zero value is never shorter than [minNonZero]; zero is a [zeroTick]. */
    fun heights(values: List<Long>, full: Float, minNonZero: Float, zeroTick: Float): List<Float> {
        val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
        return values.map { v -> if (v <= 0L) zeroTick else (full * v / max).coerceAtLeast(minNonZero) }
    }

    /** Height of a dashed average line on the same scale as [heights], measured up from the base. */
    fun lineHeight(avg: Long, values: List<Long>, full: Float): Float {
        val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
        return (full * avg.coerceAtMost(max) / max)
    }

    fun clock(hour: Int): String { val h = if (hour % 12 == 0) 12 else hour % 12; return "$h ${if (hour < 12) "am" else "pm"}" }

    /** "2 h 12 min", "45 min". */
    fun duration(min: Int): String = if (min >= 60) "${min / 60} h ${min % 60} min" else "$min min"
}
