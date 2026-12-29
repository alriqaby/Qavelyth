package com.qavelyth.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

class MainActivity : ComponentActivity() {
    private lateinit var store: ProgressStore
    private lateinit var audio: AudioPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = ProgressStore(applicationContext)
        audio = AudioPlayer(applicationContext)
        val level = loadA1(this)
        val units = level.units
        val course = Course(store, units)
        val settings = Settings(applicationContext)
        setContent {
            val dark = when (settings.theme) {
                ThemeChoice.SYSTEM -> isSystemInDarkTheme()
                ThemeChoice.LIGHT -> false
                ThemeChoice.DARK -> true
            }
            // The status bar icons must contrast with the chosen theme, not the device's.
            DisposableEffect(dark) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
                onDispose {}
            }
            SideEffect { audio.rate = settings.speed }
            AppTheme(dark) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        var route by rememberSaveable { mutableStateOf("home") }
                        val parts = route.split("/")
                        // Where a lesson was opened from, so that going back returns there.
                        var from by rememberSaveable { mutableStateOf("") }
                        fun goBack() {
                            audio.release()
                            route = when (parts[0]) {
                                "lesson" -> from.ifEmpty { "unit/${parts[1]}" }
                                "test" -> "topic/${parts[1]}"
                                "topic" -> "grammar"
                                "unit" -> "units"
                                "listen" -> "listening"
                                else -> "home"
                            }
                        }
                        BackHandler(route != "home") { goBack() }
                        val unit = if (parts[0] in listOf("unit", "lesson")) units.first { it.id == parts[1].toInt() } else null
                        val topic = if (parts[0] in listOf("topic", "test")) level.topics.first { it.id == parts[1] } else null
                        // A locked screen is never drawn, however the route was reached.
                        val locked = when (parts[0]) {
                            "lesson" -> remember(route) { !course.canOpen(parts[2]) }
                            "exam" -> remember(route) { !course.examOpen() }
                            // A unit's conversation waits for all of its lessons.
                            "listen" -> remember(route) {
                                val done = course.completed()
                                !units.first { it.id == parts[1].toInt() }.lessons.all { it.id in done }
                            }
                            "test" -> remember(route) {
                                val done = course.completed()
                                !topic!!.parts.all { Topics.learned(it, done) }
                            }
                            else -> false
                        }
                        if (locked) LaunchedEffect(route) {
                            route = when {
                                topic != null -> "topic/${topic.id}"
                                parts[0] == "listen" -> "listening"
                                else -> "units"
                            }
                        }
                        else when (parts[0]) {
                            "units" -> UnitsScreen(units, course, ::goBack, { route = "exam" }) { route = "unit/$it" }
                            "exam" -> ExamScreen(level, audio, ::goBack)
                            "unit" -> LessonsScreen(unit!!, course, ::goBack) { from = ""; route = "lesson/${unit.id}/$it" }
                            "settings" -> SettingsScreen(settings, ::goBack)
                            "mistakes" -> MistakesScreen(units, level.topics, course, audio, ::goBack)
                            "grammar" -> TopicsScreen(level.topics, course, ::goBack) { route = "topic/$it" }
                            "topic" -> TopicScreen(
                                topic!!, level.topics, units, course, ::goBack,
                                openLesson = { unitId, lessonId -> from = route; route = "lesson/$unitId/$lessonId" },
                                assess = { route = "test/${topic.id}" },
                            )
                            "test" -> TopicTestScreen(topic!!, course, audio, ::goBack)
                            "review" -> ReviewScreen(units, course, audio, ::goBack)
                            "speaking" -> SpeakingScreen(units, course, audio, ::goBack)
                            "listening" -> ListeningListScreen(level.listening, units, course, ::goBack) { route = "listen/$it" }
                            "listen" -> ListeningScreen(level.listening.first { it.getInt("unit") == parts[1].toInt() }, audio, ::goBack)
                            "lesson" -> {
                                val lesson = remember(route) { unit!!.lessons.first { it.id == parts[2] } }
                                LessonScreen(lesson, level.topics, course, audio, settings.translate, ::goBack)
                            }
                            else -> HomeScreen(
                                units, course,
                                resume = { unitId, lessonId -> from = ""; route = "lesson/$unitId/$lessonId" },
                                grammar = { route = "grammar" },
                                topics = level.topics,
                                settings = { route = "settings" },
                                mistakes = { route = "mistakes" },
                                review = { route = "review" },
                                speaking = { route = "speaking" },
                                listening = { route = "listening" },
                            ) { route = "units" }
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        audio.release()
        super.onStop()
    }

    override fun onDestroy() {
        store.close()
        super.onDestroy()
    }
}
