package com.qavelyth.app

import android.media.MediaPlayer
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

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
        context.deleteDatabase("progress.db")
        openLesson()
        app.onNodeWithTag("next").performScrollTo().performClick()
        app.onNodeWithTag("step_label").assertTextEquals("الخطوة 2 من 7")
        app.activityRule.scenario.recreate()
        app.onNodeWithTag("step_label").assertTextEquals("الخطوة 2 من 7")
        // SQLiteOpenHelper is not AutoCloseable before Android 10, so close it by hand.
        val store = ProgressStore(context)
        val saved = store.get("a1u1l1")
        store.close()
        assertTrue("position not saved", saved.step == 1)
    }

    private fun openLesson() {
        app.onNodeWithTag("level_A1").performClick()
        app.onNodeWithTag("unit_1").performClick()
        app.onNodeWithTag("lesson_a1u1l1").performClick()
    }
}
