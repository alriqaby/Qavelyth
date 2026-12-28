package com.qavelyth.app

import org.junit.Assert.assertEquals
import org.junit.Test

class TopicsTest {
    private val topic = Topic(
        "t", "t", "", emptyList(), emptyList(),
        listOf(TopicPart("a", listOf("l1"), emptyList()), TopicPart("b", listOf("l2"), emptyList())),
    )

    private fun status(done: Set<String>, a: Int?, b: Int?, wrong: Boolean = false) =
        Topics.status(topic, done, listOf(a, b), wrong)

    @Test fun finishingALessonIsNotFinishingTheRule() {
        assertEquals(TopicStatus.NEW, status(emptySet(), null, null))
        assertEquals(TopicStatus.LEARNING, status(setOf("l1"), null, null))
        assertEquals(TopicStatus.READY, status(setOf("l1", "l2"), null, null))
    }

    @Test fun completionNeedsEveryPartAndMasteryNeedsEveryAnswer() {
        val all = setOf("l1", "l2")
        assertEquals(TopicStatus.READY, status(all, 100, 50))
        assertEquals(TopicStatus.COMPLETE, status(all, 100, 75))
        assertEquals(TopicStatus.COMPLETE, status(all, 100, 100, wrong = true))
        assertEquals(TopicStatus.MASTERED, status(all, 100, 100))
    }

    @Test fun onlyWeakPartsAreAskedAgain() {
        assertEquals(listOf(0, 1), Topics.toAssess(listOf(null, null)))
        assertEquals(listOf(1), Topics.toAssess(listOf(75, 50)))
        assertEquals(listOf(0), Topics.toAssess(listOf(75, 100)))
        assertEquals(listOf(0, 1), Topics.toAssess(listOf(100, 100)))
    }
}
