package com.qavelyth.app

import android.graphics.Bitmap
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import java.io.File

/** Pictures of every part of the app, used for the written report about it. */
class ReportShots {
    @get:Rule val app = createAndroidComposeRule<MainActivity>()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val level by lazy { loadA1(context) }
    private val unit1 get() = level.units.first().lessons

    @Test fun pictureEveryPart() {
        if (Build.VERSION.SDK_INT < 29) return
        // A slow emulator launcher puts a "not responding" box over the app.
        shell("settings put global hide_error_dialogs 1")
        shell("am force-stop com.google.android.apps.nexuslauncher")
        reset()
        save("a1u1l1", Progress(completed = true, bestScore = 80))
        save("a1u1l2", Progress(step = 2))
        // Three days studied, today's not yet.
        (3L downTo 1L).forEach { ago ->
            val day = today() - ago
            val next = loadStreak(context).record(day)
            context.getSharedPreferences("streak", android.content.Context.MODE_PRIVATE).edit()
                .putInt("count", next.count).putLong("last", next.last).putInt("best", next.best)
                .putString("days", next.days.joinToString(",")).commit()
        }
        section("home") {
            shot("home")
            tag("level_A1")
            pages("units", 3)
            tag("unit_1")
            shot("lessons")
            home()
            shot("home_progress")
        }
        val types = listOf("intro", "rule", "grammar", "words", "dialogue", "practice", "quiz", "summary")
        types.forEachIndexed { step, type ->
            section(type) {
                save("a1u1l1", Progress(step = step, bestScore = 80))
                openLesson(1, "a1u1l1")
                when (type) {
                    "practice" -> { shot(type); answer(unit1[0].steps[step], 2); pages("practice_answered", 2) }
                    "quiz" -> {
                        save("a1u1l1", Progress(step = step))
                        shot(type)
                        answer(unit1[0].steps[step], 99)
                        app.onNodeWithText("إعادة الاختبار").performScrollTo()
                        shot("quiz_result")
                    }
                    "grammar" -> pages(type, 6)
                    else -> pages(type, 2)
                }
                home()
            }
        }
        fun completeLessons(ids: List<String>) = ids.forEach { save(it, Progress(completed = true, bestScore = 80)) }
        completeLessons(unit1.dropLast(1).map { it.id })
        section("story") {
            save("a1u1l5", Progress())
            openLesson(1, "a1u1l5")
            shot("story")
            val word = unit1.last().steps[0].getJSONArray("sentences").getJSONObject(0).getString("en").split(" ")[0]
            app.onAllNodes(hasText(word) and hasClickAction())[0].performClick()
            shot("story_word")
            home()
        }
        section("writing") {
            save("a1u1l5", Progress(step = 1))
            openLesson(1, "a1u1l5")
            shot("writing")
            app.onNodeWithTag("line_0_0").performScrollTo().performTextInput("my name is Sam")
            app.onNodeWithTag("line_0_1").performScrollTo().performTextInput("I am form Jeddah.")
            app.onNodeWithTag("check_0").performScrollTo().performClick()
            pages("writing_checked", 3)
            home()
        }
        exam()
        section("night") {
            reset()
            shell("cmd uimode night yes")
            Thread.sleep(2000)
            save("a1u1l1", Progress(step = 3))
            openLesson(1, "a1u1l1")
            shot("night_words")
            save("a1u1l1", Progress(step = 4))
            home()
            openLesson(1, "a1u1l1")
            shot("night_dialogue")
        }
        shell("cmd uimode night no")
    }

    private fun exam() {
        level.units.flatMap { it.lessons }.forEach { save(it.id, Progress(completed = true, bestScore = 80)) }
        val store = examStore(context)
        fun state(answers: String?, finished: Boolean = false) {
            val edit = store.edit().clear()
            if (answers != null) edit.putInt("bank", level.exam.toString().hashCode()).putLong("seed", 7).putString("answers", answers).putBoolean("finished", finished)
            edit.commit()
        }
        fun open() {
            tag("level_A1")
            app.onNodeWithTag("exam").performScrollTo().performClick()
        }
        val form = examForm(level.exam, 7)
        section("exam_intro") { state(null); open(); shot("exam_intro"); home() }
        Skill.entries.forEach { skill ->
            val name = "exam_" + skill.name.lowercase()
            section(name) {
                state("1".repeat(form.indexOfFirst { it.skill == skill }))
                open()
                shot(name)
                home()
            }
        }
        section("exam_production") { state("1".repeat(form.size)); open(); pages("exam_production", 4); home() }
        section("exam_failed") {
            state(form.indices.joinToString("") { if (it % 3 == 0) "0" else "1" }, true)
            open()
            pages("exam_failed", 2)
            home()
        }
        section("exam_passed") {
            state("1".repeat(form.size), true)
            open()
            shot("exam_passed")
            home()
            shot("home_after_exam")
        }
        state(null)
    }

    /** One failed picture must not lose the others. */
    private fun section(name: String, block: () -> Unit) {
        runCatching { home(); block() }.onFailure {
            Log.e("ReportShots", "section $name failed", it)
            println("ReportShots: section $name failed: ${it.message}")
            shot("failed_$name")
            runCatching { home() }
        }
    }

    private fun answer(step: JSONObject, count: Int) {
        val questions = step.getJSONArray("questions").map { it }.take(count)
        fun press(text: String) {
            app.onAllNodes(hasText(text) and hasClickAction() and isEnabled())[0].performScrollTo().performClick()
        }
        questions.forEach { q ->
            if (q.getString("type") == "choice") press(q.getJSONArray("options").getString(q.getInt("answer")))
            else {
                // Pool chips are numbered by the word's place in the right sentence.
                q.getString("answer").split(" ").indices.forEach {
                    app.onAllNodes(hasTestTag("pool_$it") and isEnabled())[0].performScrollTo().performClick()
                }
                press("تحقق")
            }
        }
    }

    private fun tag(tag: String) {
        app.onNodeWithTag(tag).performScrollTo().performClick()
    }

    private fun openLesson(unit: Int, lesson: String) {
        tag("level_A1")
        tag("unit_$unit")
        tag("lesson_$lesson")
    }

    private fun home() {
        repeat(4) {
            app.waitForIdle()
            var atHome = false
            app.activityRule.scenario.onActivity {
                if (it.onBackPressedDispatcher.hasEnabledCallbacks()) it.onBackPressedDispatcher.onBackPressed()
                else atHome = true
            }
            if (atHome) return
        }
    }

    private fun save(lesson: String, progress: Progress) {
        val store = ProgressStore(context)
        store.save(lesson, progress)
        store.close()
    }

    private fun reset() {
        val store = ProgressStore(context)
        store.writableDatabase.delete("lesson_progress", null, null)
        store.writableDatabase.delete("mistakes", null, null)
        store.writableDatabase.delete("cards", null, null)
        store.close()
        examStore(context).edit().clear().commit()
        context.getSharedPreferences("streak", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("writing", android.content.Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun shell(command: String) {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes() }
    }

    private fun capture(): Bitmap? {
        app.waitForIdle()
        Thread.sleep(900)
        val full = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return null
        return Bitmap.createScaledBitmap(full, 540, full.height * 540 / full.width, true)
    }

    private fun write(name: String, picture: Bitmap) {
        val dir = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: return
        File(dir, "shot_r_$name.jpg").outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 80, it) }
    }

    private fun shot(name: String) {
        capture()?.let { write(name, it) }
    }

    /** Scrolls down and pictures each new screenful, at most [max] of them. */
    private fun pages(name: String, max: Int) {
        var previous: Bitmap? = null
        for (i in 1..max) {
            val picture = capture() ?: return
            // The status bar clock changes, so compare below it.
            val body = Bitmap.createBitmap(picture, 0, 80, picture.width, picture.height - 160)
            if (previous?.sameAs(body) == true) return
            write("${name}_$i", picture)
            previous = body
            shell("input swipe 540 1700 540 650 900")
        }
    }
}
