package com.ajstudio.pomodecklauncher.domain

/**
 * The facts each usage page hands to its Pomo reading. "line" is the plain fact line, shown when no model can write the reading.
 * All of it comes from [PagesData], the same source as the charts.
 */
object PageFacts {
    private fun min(ms: Long) = ((ms + 30_000) / 60_000).toInt()
    private fun dur(ms: Long) = ChartMath.duration(min(ms))

    fun today(p: PagesData): Map<String, String> = buildMap {
        put("today", min(p.todayMs).toString())
        p.usualByNowMs?.let { put("usual", min(it).toString()) }
        put("line", "Today ${dur(p.todayMs)}." + (p.usualByNowMs?.let { " Usual by now ${dur(it)}." } ?: ""))
    }

    fun week(p: PagesData): Map<String, String> = buildMap {
        val avg = p.weekMs / 7
        put("today", min(p.todayMs).toString())
        put("week", min(p.weekMs).toString())
        val change = p.prevWeekMs?.takeIf { it > 0 }?.let { Math.round((p.weekMs - it) * 100.0 / it).toInt() }
        change?.let { put("change_pct", it.toString()) }
        put("line", "This week ${dur(p.weekMs)}, about ${dur(avg)} a day." +
            (change?.let { " ${Math.abs(it)} percent ${if (it < 0) "less" else "more"} than the week before." } ?: ""))
    }

    fun patterns(p: PagesData): Map<String, String> = buildMap {
        val late = p.nights.count { it >= 10 }
        put("today", min(p.todayMs).toString())
        put("late_nights", late.toString())
        var line = "Late nights this week: $late of ${p.nights.size}."
        val b = p.bursts.firstOrNull()
        val l = p.longSessions.firstOrNull()
        if (b != null) { put("label", b.label); line += " ${b.label} was opened ${times(b.opens)} in ${b.spanMin} min." }
        else if (l != null) { put("label", l.label); line += " Longest session: ${l.label}, ${min(l.ms)} min." }
        put("line", line)
    }

    /** "1 time", "3 times". */
    fun times(n: Int) = if (n == 1) "1 time" else "$n times"

    fun app(d: AppDetail): Map<String, String> = mapOf(
        "label" to d.label, "today" to min(d.todayMs).toString(), "week" to min(d.weekMs).toString(), "opens" to d.opensToday.toString(),
        "line" to "${d.label}: ${dur(d.todayMs)} today, ${dur(d.weekMs)} this week, opened ${times(d.opensToday)} today.",
    )
}
