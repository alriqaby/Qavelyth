package com.qavelyth.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionTest {
    private val order = listOf("l1", "l2", "l3")

    @Test fun onlyTheFirstLessonIsOpenAtTheStart() {
        assertEquals(listOf("l1"), order.filter { Progression.isOpen(order, emptySet(), it) })
    }

    @Test fun finishingALessonOpensTheNextAndKeepsItself() {
        assertEquals(listOf("l1", "l2"), order.filter { Progression.isOpen(order, setOf("l1"), it) })
    }

    @Test fun noSkippingEvenWithALaterLessonFinishedEarlier() {
        val done = setOf("l3")
        assertFalse(Progression.isOpen(order, done, "l2"))
        assertTrue(Progression.isOpen(order, done, "l3"))
        assertFalse(Progression.allDone(order, done))
        assertFalse(Progression.isOpen(order, done, "unknown"))
    }
}
