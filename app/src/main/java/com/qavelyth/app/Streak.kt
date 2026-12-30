package com.qavelyth.app

import android.content.Context

/** Days in a row with a finished lesson or review. [days] keeps the last week, for the dots. */
data class Streak(val count: Int = 0, val last: Long = 0, val best: Int = 0, val days: List<Long> = emptyList()) {
    fun doneToday(today: Long) = count > 0 && last == today

    /** The flame survives until the end of the day after the last one studied. */
    fun current(today: Long) = if (today - last <= 1) count else 0

    fun record(today: Long): Streak {
        // Already counted; a clock moved backwards changes nothing either.
        if (count > 0 && today <= last) return this
        val next = current(today) + 1
        return Streak(next, today, maxOf(best, next), (days + today).filter { it > today - 7 })
    }
}

private fun streakStore(context: Context) = context.getSharedPreferences("streak", Context.MODE_PRIVATE)

fun loadStreak(context: Context): Streak {
    val prefs = streakStore(context)
    return Streak(
        prefs.getInt("count", 0),
        prefs.getLong("last", 0),
        prefs.getInt("best", 0),
        prefs.getString("days", "").orEmpty().split(",").mapNotNull { it.toLongOrNull() },
    )
}

/** Call when a lesson or a review session is finished. */
fun recordStudy(context: Context) {
    val next = loadStreak(context).record(today())
    streakStore(context).edit()
        .putInt("count", next.count).putLong("last", next.last).putInt("best", next.best)
        .putString("days", next.days.joinToString(",")).apply()
}

/** "يوم واحد", "يومان", "3 أيام", "11 يوماً". */
fun dayCount(n: Int) = when {
    n == 1 -> "يوم واحد"
    n == 2 -> "يومان"
    n in 3..10 -> "$n أيام"
    else -> "$n يوماً"
}
