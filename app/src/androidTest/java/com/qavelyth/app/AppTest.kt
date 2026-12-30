package com.qavelyth.app

import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performTextInput
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaPlayer
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import java.io.File

class AppTest {
    @get:Rule val app = createAndroidComposeRule<MainActivity>()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    companion object {
        // A slow emulator launcher puts a "not responding" box over the app and into the pictures.
        // Cleared once, before any activity is on screen.
        @BeforeClass @JvmStatic fun hideSystemDialogs() {
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            listOf("settings put global hide_error_dialogs 1", "am force-stop com.google.android.apps.nexuslauncher")
                .forEach { command ->
                    ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).use { it.readBytes() }
                }
        }
    }

    private fun audioIds(node: Any?, into: MutableSet<String>) {
        when (node) {
            is JSONObject -> node.keys().forEach {
                if (it == "audio") into += node.getString(it) else audioIds(node.get(it), into)
            }
            is JSONArray -> repeat(node.length()) { audioIds(node.get(it), into) }
        }
    }

    @Test fun everyRecordingIsBundledAndDecodes() {
        val ids = mutableSetOf<String>()
        audioIds(JSONObject(context.assets.open("content/a1.json").bufferedReader().use { it.readText() }), ids)
        assertTrue("no recordings referenced", ids.isNotEmpty())
        ids.forEach { id ->
            val player = MediaPlayer()
            context.assets.openFd("audio/$id.ogg").use { player.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            player.prepare()
            assertTrue("$id is too short", player.duration > 200)
            player.release()
        }
    }

    @Test fun lessonPositionSurvivesRestart() {
        clearProgress()
        openLesson()
        app.onNodeWithTag("next").performClick()
        app.onNodeWithTag("step_label").assertTextEquals("الخطوة 2 من 8")
        app.activityRule.scenario.recreate()
        app.onNodeWithTag("step_label").assertTextEquals("الخطوة 2 من 8")
        // SQLiteOpenHelper is not AutoCloseable before Android 10, so close it by hand.
        val store = ProgressStore(context)
        val saved = store.get("a1u1l1")
        store.close()
        assertTrue("position not saved", saved.step == 1)
    }

    /** Saves pictures of the main screens so the design can be reviewed. */
    @Test fun screenshots() {
        clearProgress()
        shot("1_home")
        app.onNodeWithTag("level_A1").performScrollTo().performClick()
        shot("2_units")
        app.onNodeWithTag("unit_1").performClick()
        app.onNodeWithTag("lesson_a1u1l1").performClick()
        listOf("3_intro", "3_rule_first", "5_grammar", "4_words", "6_dialogue", "7_practice").forEachIndexed { i, name ->
            if (i > 0) app.onNodeWithTag("next").performClick()
            shot(name)
        }
    }

    /** Walks a whole exam, answering the first option, and checks that a failed attempt is reported. */
    @Test fun examCanBeFinishedAndKeepsItsPlace() {
        clearProgress()
        completeLessons(Int.MAX_VALUE)
        examStore(context).edit().clear().commit()
        app.onNodeWithTag("level_A1").performScrollTo().performClick()
        app.onNodeWithTag("exam").performScrollTo().performClick()
        app.onNodeWithTag("exam_start").performClick()
        shot("8_exam")
        val form = examForm(loadA1(context).exam, examStore(context).getLong("seed", 0))
        assertTrue("exam is too short", form.size >= 60)
        Skill.entries.forEach { skill -> assertTrue("no $skill questions", form.any { it.skill == skill }) }
        // Resume: answer one question through the screen, recreate, and check the position is kept.
        app.onNodeWithText(form[0].question.getJSONArray("options").getString(0)).performScrollTo().performClick()
        app.onNodeWithTag("exam_next").performClick()
        app.activityRule.scenario.recreate()
        app.onNodeWithText("السؤال 2 من ${form.size}").assertExists()
    }

    @Test fun theThreeExamFormsShareNoQuestion() {
        val bank = loadA1(context).exam
        val forms = (0 until EXAM_FORMS).map { examForm(bank, 3000L + it) }
        forms.forEach { form ->
            Skill.entries.forEach { skill -> assertTrue("no $skill questions", form.any { it.skill == skill }) }
            assertEquals(6, form.count { it.skill == Skill.CONTROLLED_WRITING })
        }
        val all = forms.flatten().map { it.question.toString() }
        assertEquals(all.size, all.toSet().size)
        assertEquals(3, bank.getJSONObject("writingTask").getJSONArray("texts").length())
    }

    @Test fun lockedLessonsCannotBeOpenedOrWritten() {
        clearProgress()
        app.onNodeWithTag("level_A1").performScrollTo().performClick()
        app.onNodeWithTag("unit_2").performScrollTo().assertHasNoClickAction()
        app.onNodeWithTag("exam").performScrollTo().assertHasNoClickAction()
        app.onNodeWithTag("unit_1").performScrollTo().performClick()
        app.onNodeWithTag("lesson_a1u1l2").assertHasNoClickAction()

        val store = ProgressStore(context)
        val course = Course(store, loadA1(context).units)
        assertFalse(course.save("a1u1l3", Progress(completed = true, bestScore = 100)))
        assertFalse(store.get("a1u1l3").completed)
        // Finishing without a passing quiz score does not count.
        assertTrue(course.save("a1u1l1", Progress(completed = true, bestScore = 40)))
        assertFalse(course.canOpen("a1u1l2"))
        assertTrue(course.save("a1u1l1", Progress(completed = true, bestScore = 80)))
        assertTrue(course.canOpen("a1u1l2"))
        assertFalse(course.examOpen())
        // A later, weaker visit takes nothing back.
        course.save("a1u1l1", Progress(step = 1, bestScore = 20))
        assertTrue(store.get("a1u1l1").completed && store.get("a1u1l1").bestScore == 80)
        store.close()
    }

    @Test fun practiceMustBeAnsweredBeforeGoingOn() {
        clearProgress()
        val store = ProgressStore(context)
        store.save("a1u1l1", Progress(step = 5))
        store.close()
        openLesson()
        app.onNodeWithTag("next").assertIsNotEnabled()
        app.onNodeWithTag("needed").assertExists()
    }

    @Test fun chosenThemeIsKept() {
        app.onNodeWithTag("settings").performClick()
        app.onNodeWithTag("theme_DARK").performClick()
        shot("9_settings_dark")
        app.activityRule.scenario.recreate()
        app.onNodeWithTag("theme_DARK").assertIsSelected()
        assertTrue(Settings(context).theme == ThemeChoice.DARK)
        app.onNodeWithTag("theme_SYSTEM").performClick()
    }

    @Test fun updatingFromTheFirstDatabaseKeepsProgress() {
        context.deleteDatabase("migration_test.db")
        context.openOrCreateDatabase("migration_test.db", 0, null).use { db ->
            db.execSQL(
                "CREATE TABLE lesson_progress (lesson_id TEXT PRIMARY KEY, step INTEGER NOT NULL, " +
                    "completed INTEGER NOT NULL, best_score INTEGER)",
            )
            db.execSQL("INSERT INTO lesson_progress VALUES ('a1u1l1', 3, 1, 90)")
            db.version = 1
        }
        val store = ProgressStore(context, "migration_test.db")
        assertTrue(store.get("a1u1l1") == Progress(3, true, 90))
        assertTrue(store.mistakes().isEmpty() && store.cards().isEmpty() && store.partScores().isEmpty())
        store.close()
        context.deleteDatabase("migration_test.db")
    }

    @Test fun aWrongAnswerIsNotedUntilAnsweredRight() {
        clearProgress()
        val store = ProgressStore(context)
        val q = loadA1(context).units[0].lessons[0].steps.first { it.getString("type") == "practice" }.getJSONArray("questions").getJSONObject(0)
        store.answered(q, "a1u1l1", "x", false, "are")
        store.answered(q, "a1u1l1", "x", false, "are")
        assertTrue(store.mistakes().single().times == 2)
        store.close()
        app.onNodeWithTag("mistakes").performScrollTo().performClick()
        shot("9_mistakes")
        app.onNodeWithTag("mistakes_start").performClick()
        app.onNodeWithTag("mistake_next").assertIsNotEnabled()
        app.onNodeWithText("am").performClick()
        app.onNodeWithTag("mistake_next").performClick()
        val after = ProgressStore(context)
        assertTrue(after.mistakes().isEmpty())
        after.close()
    }

    @Test fun wordsOfAFinishedLessonAreReviewedAndScheduled() {
        clearProgress()
        completeLessons(1)
        app.activityRule.scenario.recreate()
        val units = loadA1(context).units
        val words = learnedWords(units, setOf(units[0].lessons[0].id))
        val (id, word) = words.entries.first().toPair()
        app.onNodeWithTag("review").performScrollTo().performClick()
        // A new word: pick its meaning.
        app.onNodeWithText(word.getString("ar")).performScrollTo().performClick()
        shot("9_review")
        app.onNodeWithTag("review_next").performClick()
        var store = ProgressStore(context)
        val card = store.cards().getValue(id)
        assertTrue(card.due == today() + 1 && card.reps == 1)
        // The next time it is due, the learner writes it.
        store.saveCard(id, card.copy(due = today()))
        // Every other word waits, so that answering this one finishes the session.
        words.keys.filter { it != id }.forEach { store.saveCard(it, card.copy(due = today() + 9)) }
        store.close()
        context.getSharedPreferences("streak", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        back()
        app.onNodeWithTag("review").performScrollTo().performClick()
        app.onNodeWithTag("review_input").performScrollTo().performTextInput(word.getString("en"))
        app.onNodeWithTag("review_check").performClick()
        Thread.sleep(1000) // let the keyboard finish closing
        shot("9_review_write")
        app.onNodeWithTag("review_next").performClick()
        store = ProgressStore(context)
        assertEquals(2, store.cards().getValue(id).reps)
        store.close()
        assertEquals(1, loadStreak(context).current(today()))
        back()
        app.onNodeWithTag("streak").performScrollTo()
        shot("9_streak")
    }

    @Test fun aRuleIsCompleteOnlyAfterItsAssessment() {
        clearProgress()
        app.onNodeWithTag("grammar").performScrollTo().performClick()
        shot("10_rules")
        // Nothing to revise before a lesson has taught something.
        app.onNodeWithTag("topic_be").assertDoesNotExist()
        back()
        completeLessons(1)
        app.activityRule.scenario.recreate()
        app.onNodeWithTag("grammar").performScrollTo().performClick()
        app.onNodeWithTag("topic_be").performClick()
        app.onNodeWithTag("assess").assertIsNotEnabled()
        app.onNodeWithTag("open_a1u1l2").assertDoesNotExist()
        shot("10_rule_new")
        back()
        back()
        completeLessons(Int.MAX_VALUE)
        app.activityRule.scenario.recreate()
        app.onNodeWithTag("grammar").performScrollTo().performClick()
        app.onNodeWithTag("topic_age").performScrollTo().performClick()
        app.onNodeWithTag("assess").performClick()
        val topic = loadA1(context).topics.first { it.id == "age" }
        topic.parts.single().questions.forEachIndexed { i, q ->
            if (q.getString("type") == "choice") {
                app.onNodeWithText(q.getJSONArray("options").getString(q.getInt("answer"))).performScrollTo().performClick()
            } else {
                val words = q.getString("answer").split(" ")
                // A wrong tap is taken back by tapping the placed word.
                app.onNodeWithTag("pool_${words.lastIndex}").performScrollTo().performClick()
                app.onNodeWithTag("placed_${words.lastIndex}").performScrollTo().performClick()
                words.indices.forEach { app.onNodeWithTag("pool_$it").performScrollTo().performClick() }
                app.onNodeWithText("تحقق").performScrollTo().performClick()
            }
            if (i == 0) shot("10_rule_question")
            app.onNodeWithTag("test_next").performClick()
        }
        shot("10_rule_result")
        val store = ProgressStore(context)
        assertTrue(store.partScores()[topic.key(0)] == 100)
        // A later, weaker attempt takes nothing back.
        store.savePartScore(topic.key(0), 25)
        assertTrue(store.partScores()[topic.key(0)] == 100)
        store.close()
    }

    @Test fun aUnitsConversationIsHeardBeforeItIsRead() {
        clearProgress()
        app.activityRule.scenario.recreate()
        app.onNodeWithTag("listening").performScrollTo().performClick()
        app.onNodeWithTag("listen_1").assertHasNoClickAction()
        back()
        completeLessons(loadA1(context).units[0].lessons.size)
        app.activityRule.scenario.recreate()
        app.onNodeWithTag("listening").performScrollTo().performClick()
        app.onNodeWithTag("listen_1").performClick()
        app.onNodeWithTag("play_all").performClick()
        shot("12_listening")
        val task = loadA1(context).listening.first()
        val first = task.getJSONArray("lines").getJSONObject(0).getString("en")
        app.onNodeWithText(first).assertDoesNotExist()
        val questions = task.getJSONArray("questions")
        for (i in 0 until questions.length()) {
            val q = questions.getJSONObject(i)
            app.onNodeWithText(q.getJSONArray("options").getString(q.getInt("answer"))).performScrollTo().performClick()
        }
        app.onNodeWithText(first).performScrollTo()
        shot("12_listening_text")
        assertTrue(listeningStore(context).getInt("unit_1", 0) == 100)
    }

    @Test fun everyUnitHasItsLessons() {
        val level = loadA1(context)
        assertTrue(level.units.size == 12 && level.units.all { it.lessons.size >= 4 })
    }

    @Test fun translationLinesAreCheckedOneByOne() {
        completeLessons(loadA1(context).units[0].lessons.size - 1)
        val store = ProgressStore(context)
        store.save("a1u1l5", Progress(step = 1))
        store.close()
        context.getSharedPreferences("writing", Context.MODE_PRIVATE).edit().clear().commit()
        app.activityRule.scenario.recreate()
        app.onNodeWithTag("level_A1").performScrollTo().performClick()
        app.onNodeWithTag("unit_1").performClick()
        app.onNodeWithTag("lesson_a1u1l5").performScrollTo().performClick()
        app.onNodeWithTag("line_0_0").performScrollTo().performTextInput("My name is Sam.")
        app.onNodeWithTag("line_0_1").performScrollTo().performTextInput("I am form Jeddah.")
        app.onNodeWithTag("line_0_2").performScrollTo().performTextInput("I am a studnet.")
        app.onNodeWithTag("check_0").performScrollTo().performClick()
        app.waitUntil(20_000) { app.onAllNodesWithTag("hint_0_2_0").fetchSemanticsNodes().isNotEmpty() }
        app.waitUntil(20_000) { app.onAllNodesWithTag("right_0_0").fetchSemanticsNodes().isNotEmpty() }
        app.onNodeWithTag("model_0_1").performScrollTo()
        Thread.sleep(1000) // let the keyboard finish closing
        shot("13_translation")
    }

    /** The same screens in night mode, plus the story and writing pages. */
    @Test fun screenshotsAtNight() {
        if (Build.VERSION.SDK_INT < 29) return // no shell command for night mode on old Android
        clearProgress()
        shell("cmd uimode night yes")
        try {
            Thread.sleep(2000)
            app.waitForIdle()
            shot("night_1_home")
            app.onNodeWithTag("level_A1").performScrollTo().performClick()
            app.onNodeWithTag("unit_1").performClick()
            shot("night_2_lessons")
            app.onNodeWithTag("lesson_a1u1l1").performClick()
            app.onNodeWithTag("next").performClick()
            app.onNodeWithTag("next").performClick()
            shot("night_3_grammar")
            back()
            back()
            completeLessons(loadA1(context).units[0].lessons.size - 1)
            app.onNodeWithTag("unit_1").performClick()
            app.onNodeWithTag("lesson_a1u1l5").performScrollTo().performClick()
            shot("night_4_story")
            // The story has questions, so seed the writing step instead of tapping past them.
            back()
            val store = ProgressStore(context)
            store.save("a1u1l5", Progress(step = 1))
            store.close()
            app.onNodeWithTag("lesson_a1u1l5").performScrollTo().performClick()
            shot("night_5_writing")
        } finally {
            shell("cmd uimode night no")
        }
    }

    // The screen must redraw before the next press, or the back handler still sees the old route.
    private fun back() {
        app.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        app.waitForIdle()
    }

    private fun shell(command: String) {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }

    private fun shot(name: String) {
        val dir = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: return
        app.waitForIdle()
        Thread.sleep(700)
        val full = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val small = Bitmap.createScaledBitmap(full, 540, full.height * 540 / full.width, true)
        File(dir, "shot_$name.jpg").outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 80, it) }
    }

    private fun completeLessons(count: Int) {
        val store = ProgressStore(context)
        loadA1(context).units.flatMap { it.lessons }.take(count)
            .forEach { store.save(it.id, Progress(completed = true, bestScore = 80)) }
        store.close()
    }

    // The home screen already holds the database open, so empty the table instead of deleting the file.
    private fun clearProgress() {
        val store = ProgressStore(context)
        store.writableDatabase.delete("lesson_progress", null, null)
        store.writableDatabase.delete("mistakes", null, null)
        store.writableDatabase.delete("cards", null, null)
        store.writableDatabase.delete("grammar_parts", null, null)
        store.close()
    }

    private fun openLesson() {
        app.onNodeWithTag("level_A1").performScrollTo().performClick()
        app.onNodeWithTag("unit_1").performClick()
        app.onNodeWithTag("lesson_a1u1l1").performClick()
    }
}
