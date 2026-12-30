package com.qavelyth.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationTest {
    private fun right(typed: String, vararg accept: String) =
        assertTrue(typed, checkTranslation(typed, accept.toList()) is Verdict.Right)

    private fun problems(typed: String, vararg accept: String) =
        (checkTranslation(typed, accept.toList()) as Verdict.Close).problems

    @Test fun otherRightWaysOfWritingPass() {
        right("I'm a student.", "I am a student.")
        right("I’m a student", "I am a student.")
        right("He isn't a student.", "He is not a student.")
        right("He's not a student.", "He is not a student.")
        right("I can't swim.", "I can not swim.")
        right("I cannot swim.", "I can not swim.")
        right("My mom is a teacher.", "My mother is a teacher.")
        right("I have 1 brother.", "I have one brother.")
        right("I don't watch TV.", "I do not watch television.")
        right("Today it is sunny.", "It is sunny today.", "Today it is sunny.")
    }

    @Test fun capitalsAndTheClosingMarkAreMentionedButNotWrong() {
        assertEquals(
            Verdict.Right(emptyList()),
            checkTranslation("I am from Jeddah.", listOf("I am from Jeddah.")),
        )
        val verdict = checkTranslation("i am from jeddah", listOf("I am from Jeddah.")) as Verdict.Right
        assertEquals(3, verdict.notes.size)
    }

    @Test fun wrongWordsArePointedAt() {
        assertTrue(problems("I am form Jeddah.", "I am from Jeddah.").single().contains("form"))
        assertTrue(problems("I am studnet.", "I am a student.").size == 2)
        assertTrue(problems("He are a student.", "He is a student.").single().contains("are"))
        assertTrue(problems("I am very very hungry.", "I am very hungry.").single().contains("زائدة"))
        assertEquals(listOf("الكلمات صحيحة، راجع ترتيبها."), problems("Is this how much?", "How much is this?"))
    }

    @Test fun somethingElseIsCalledDifferentNotWrong() {
        assertEquals(Verdict.Different, checkTranslation("Good morning everyone", listOf("I am a student.")))
    }
}
