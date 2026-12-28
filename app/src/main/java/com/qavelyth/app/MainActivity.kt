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
                        fun goBack() {
                            audio.release()
                            route = when (parts[0]) {
                                "lesson" -> "unit/${parts[1]}"
                                "unit" -> "units"
                                else -> "home"
                            }
                        }
                        BackHandler(route != "home") { goBack() }
                        val unit = parts.getOrNull(1)?.toInt()?.let { id -> units.first { it.id == id } }
                        // A locked screen is never drawn, however the route was reached.
                        val locked = when (parts[0]) {
                            "lesson" -> remember(route) { !course.canOpen(parts[2]) }
                            "exam" -> remember(route) { !course.examOpen() }
                            else -> false
                        }
                        if (locked) LaunchedEffect(route) { route = "units" }
                        else when (parts[0]) {
                            "units" -> UnitsScreen(units, course, ::goBack, { route = "exam" }) { route = "unit/$it" }
                            "exam" -> ExamScreen(level, audio, ::goBack)
                            "unit" -> LessonsScreen(unit!!, course, ::goBack) { route = "lesson/${unit.id}/$it" }
                            "settings" -> SettingsScreen(settings, ::goBack)
                            "mistakes" -> MistakesScreen(units, course, audio, ::goBack)
                            "review" -> ReviewScreen(units, course, audio, ::goBack)
                            "lesson" -> {
                                val lesson = remember(route) { unit!!.lessons.first { it.id == parts[2] } }
                                LessonScreen(lesson, course, audio, settings.translate) { audio.release(); route = "unit/${parts[1]}" }
                            }
                            else -> HomeScreen(
                                units, course,
                                resume = { unitId, lessonId -> route = "lesson/$unitId/$lessonId" },
                                settings = { route = "settings" },
                                mistakes = { route = "mistakes" },
                                review = { route = "review" },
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
