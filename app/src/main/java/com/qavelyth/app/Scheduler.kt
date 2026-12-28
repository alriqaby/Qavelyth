package com.qavelyth.app

import kotlin.math.roundToInt

/** When a word was last seen and when it should come back. [ease] is in thousandths. */
data class Card(val due: Long, val interval: Int = 0, val ease: Int = 2500, val reps: Int = 0, val lapses: Int = 0)

enum class Grade(val label: String) { AGAIN("نسيتها"), HARD("صعبة"), GOOD("جيدة"), EASY("سهلة") }

/** A simplified SM-2: each success spreads the word further apart, a failure brings it back today. */
object Scheduler {
    private const val MIN_EASE = 1300
    private const val MAX_DAYS = 365

    fun review(card: Card, grade: Grade, today: Long): Card {
        val ease = maxOf(
            MIN_EASE,
            card.ease + when (grade) {
                Grade.AGAIN -> -200
                Grade.HARD -> -150
                Grade.GOOD -> 0
                Grade.EASY -> 150
            },
        )
        val days = when (grade) {
            Grade.AGAIN -> 0
            Grade.HARD -> maxOf(1, (card.interval * 1.2).roundToInt())
            Grade.GOOD -> when (card.reps) {
                0 -> 1
                1 -> 3
                else -> maxOf(card.interval + 1, (card.interval * card.ease / 1000.0).roundToInt())
            }
            Grade.EASY -> if (card.reps == 0) 4 else maxOf(card.interval + 2, (card.interval * card.ease * 1.3 / 1000.0).roundToInt())
        }.coerceAtMost(MAX_DAYS)
        return Card(
            due = today + days,
            interval = days,
            ease = ease,
            reps = if (grade == Grade.AGAIN) 0 else card.reps + 1,
            lapses = card.lapses + if (grade == Grade.AGAIN && card.reps > 0) 1 else 0,
        )
    }
}
