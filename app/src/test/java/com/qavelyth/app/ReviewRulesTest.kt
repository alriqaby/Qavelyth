package com.qavelyth.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewRulesTest {
    @Test fun aWordMovesFromRecognisingToUsing() {
        assertEquals(Exercise.CHOOSE, exerciseFor(null))
        val steps = (1..4).map { exerciseFor(Card(0, reps = it)) }
        assertEquals(listOf(Exercise.WRITE, Exercise.LISTEN, Exercise.SENTENCE, Exercise.SENTENCE), steps)
    }

    @Test fun typedWordsAreCheckedWithOneSlipForgivenOnce() {
        assertEquals(WordAnswer.RIGHT, checkWord("Name ", listOf("name")))
        assertEquals(WordAnswer.RIGHT, checkWord("a name", listOf("name")))
        assertEquals(WordAnswer.RIGHT, checkWord("home", listOf("house", "home")))
        assertEquals(WordAnswer.RIGHT, checkWord("the", listOf("the")))
        assertEquals(WordAnswer.NEARLY, checkWord("studnet", listOf("student")))
        assertEquals(WordAnswer.NEARLY, checkWord("form", listOf("from")))
        assertEquals(WordAnswer.WRONG, checkWord("an", listOf("am")))
        assertEquals(WordAnswer.WRONG, checkWord("teacher", listOf("student")))
    }
}
