package com.qavelyth.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SchedulerTest {
    private val day = 1000L

    @Test fun successesSpreadTheWordFurtherApart() {
        var card = Card(day)
        val gaps = (1..5).map { card = Scheduler.review(card, Grade.GOOD, card.due); card.interval }
        assertEquals(listOf(1, 3, 8), gaps.take(3))
        assertTrue(gaps.zipWithNext().all { (a, b) -> b > a })
    }

    @Test fun forgettingBringsItBackTodayAndMakesItHarder() {
        val learned = Card(day, interval = 8, reps = 3)
        val lapsed = Scheduler.review(learned, Grade.AGAIN, day)
        assertEquals(Card(day, 0, 2300, 0, 1), lapsed)
    }

    @Test fun easeAndGapStayWithinLimits() {
        var card = Card(day)
        repeat(20) { card = Scheduler.review(card, Grade.HARD, card.due) }
        assertEquals(1300, card.ease)
        repeat(20) { card = Scheduler.review(card, Grade.EASY, card.due) }
        assertEquals(365, card.interval)
    }
}
