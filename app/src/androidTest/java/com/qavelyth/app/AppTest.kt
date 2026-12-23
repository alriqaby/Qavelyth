package com.qavelyth.app

import android.graphics.Bitmap
import android.media.MediaPlayer
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class AppTest {
    @get:Rule val app = createAndroidComposeRule<MainActivity>()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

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
        app.onNodeWithTag("step_label").assertTextEquals("الخطوة 2 من 7")
        app.activityRule.scenario.recreate()
        app.onNodeWithTag("step_label").assertTextEquals("الخطوة 2 من 7")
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
        app.onNodeWithTag("level_A1").performClick()
        shot("2_units")
        app.onNodeWithTag("unit_1").performClick()
        app.onNodeWithTag("lesson_a1u1l1").performClick()
        listOf("3_intro", "4_words", "5_grammar", "6_dialogue", "7_practice").forEachIndexed { i, name ->
            if (i > 0) app.onNodeWithTag("next").performClick()
            shot(name)
        }
    }

    private fun shot(name: String) {
        val dir = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: return
        app.waitForIdle()
        Thread.sleep(700)
        val full = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val small = Bitmap.createScaledBitmap(full, 540, full.height * 540 / full.width, true)
        File(dir, "shot_$name.jpg").outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 80, it) }
    }

    // The home screen already holds the database open, so empty the table instead of deleting the file.
    private fun clearProgress() {
        val store = ProgressStore(context)
        store.writableDatabase.delete("lesson_progress", null, null)
        store.close()
    }

    private fun openLesson() {
        app.onNodeWithTag("level_A1").performClick()
        app.onNodeWithTag("unit_1").performClick()
        app.onNodeWithTag("lesson_a1u1l1").performClick()
    }
}
