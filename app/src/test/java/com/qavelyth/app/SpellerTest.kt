package com.qavelyth.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpellerTest {
    private val content = File("src/main/assets/content/a1.json").readText()
    private val speller = File("src/main/assets/spell/words.txt").useLines {
        Speller(it, Speller.studiedWords(content.lineSequence()))
    }

    private fun fixes(text: String) = speller.check(text).flatMap { it.fixes }
    private fun clean(text: String) = assertEquals(text, emptyList<Note>(), speller.check(text))

    @Test fun everyRightWayOfWritingItPasses() {
        clean("I am a student. I'm a student. I’m from Jeddah.")
        clean("He is not here. He isn't here. He's not here.")
        clean("I do not like it. I don't like it. I can't go. I cannot go. She won't come.")
        clean("It's seven o'clock. My brother's car is new. My parents' house is big.")
        clean("OK. Okay. ok. My email is new. I watch TV on Monday in March.")
        clean("Omar and Noor live in Riyadh. Mohammed is Sara's cousin.")
        clean("You and I are friends. My friend and I are here. The boy with you is happy.")
        clean("I have a university book, an hour and an apple. I had had lunch.")
        clean("Does he like tea? She likes tea. They like tea. Where is he?")
    }

    @Test fun misspellingsGetTheRightWordFirst() {
        assertEquals("student", fixes("I am a studnet.").first())
        assertEquals("because", fixes("I stay becuase it rains.").first())
        assertEquals("beautiful", fixes("The city is beutiful.").first())
        assertTrue("friend" in fixes("He is my freind."))
        assertEquals("Monday", fixes("Today is Mondey.").first())
    }

    @Test fun apostrophesAndCapitalsAreAskedFor() {
        assertEquals(listOf("I'm"), fixes("Im happy."))
        assertEquals(listOf("don't"), fixes("I dont know."))
        assertEquals(listOf("doesn't"), fixes("He does'nt know."))
        assertEquals(listOf("I"), fixes("Yes, i am."))
        assertEquals(listOf("English"), fixes("I speak english."))
        assertEquals(listOf("Monday"), fixes("See you on monday."))
        assertEquals(listOf("a lot"), fixes("I read alot."))
    }

    @Test fun commonBeginnerMistakesAreNoticed() {
        assertEquals(listOf("is"), fixes("He are tall."))
        assertEquals(listOf("am"), fixes("I is tall."))
        assertEquals(listOf("are"), fixes("Yes, they is here."))
        assertEquals(listOf("likes"), fixes("She like tea."))
        assertEquals(listOf("go"), fixes("We goes home."))
        assertEquals(listOf("has"), fixes("He have a car."))
        assertEquals(listOf("an"), fixes("I eat a apple."))
        assertEquals(listOf("a"), fixes("I have an book."))
        assertEquals(1, speller.check("I see the the cat.").size)
    }

    @Test fun nothingInTheCourseItselfIsFlagged() {
        val sentences = Regex("\"(?:en|model)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(content)
            .map { it.groupValues[1].replace("\\n", " ").replace("\\\"", "\"") }
            .filter { "___" !in it }.toList()
        assertTrue(sentences.size > 500)
        val flagged = sentences.flatMap { s ->
            // A single word or phrase is not a sentence, so its capitals are not judged here.
            speller.check(s).map { "$s -> ${it.message}" }
        }
        assertEquals(flagged.take(15).joinToString("\n"), 0, flagged.size)
    }
}
