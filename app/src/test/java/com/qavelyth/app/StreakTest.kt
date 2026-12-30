package com.qavelyth.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreakTest {
    @Test fun countsDaysInARowOnce() {
        val two = Streak().record(100).record(100).record(101)
        assertEquals(2, two.count)
        assertEquals(listOf(100L, 101L), two.days)
        assertTrue(two.doneToday(101))
    }

    @Test fun aMissedDayStartsAgainButTheBestStays() {
        val three = Streak().record(100).record(101).record(102)
        assertEquals(3, three.current(103))
        assertFalse(three.doneToday(103))
        assertEquals(0, three.current(104))
        val again = three.record(104)
        assertEquals(1, again.count)
        assertEquals(3, again.best)
    }

    @Test fun aClockMovedBackChangesNothing() {
        val streak = Streak().record(100).record(101)
        assertEquals(streak, streak.record(99))
    }

    @Test fun keepsOnlyTheLastWeek() {
        val long = (1L..10L).fold(Streak()) { s, day -> s.record(day) }
        assertEquals((4L..10L).toList(), long.days)
        assertEquals(10, long.count)
    }

    @Test fun examFormsFollowEachOther() {
        var seed = nextSeed(0, 1_000_000_007)
        assertEquals(0, formOf(seed))
        listOf(1, 2, 0).forEach {
            seed = nextSeed(seed, 1_000_000_123)
            assertEquals(it, formOf(seed))
        }
    }
}
