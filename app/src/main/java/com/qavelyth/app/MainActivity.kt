package com.qavelyth.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

private val Light = lightColorScheme(
    primary = Color(0xFF5B21D9), secondary = Color(0xFF00697A),
    background = Color(0xFFFBF9FF), surface = Color(0xFFFBF9FF),
    surfaceContainerHighest = Color(0xFFEDE8FB),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFC3A6FF), secondary = Color(0xFF5CE1F2),
    background = Color(0xFF07042A), surface = Color(0xFF07042A),
    surfaceContainerHighest = Color(0xFF1A1550),
)

class MainActivity : ComponentActivity() {
    private lateinit var store: ProgressStore
    private lateinit var audio: AudioPlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = ProgressStore(applicationContext)
        audio = AudioPlayer(applicationContext)
        val units = loadA1(this)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(Modifier.fillMaxSize()) {
                        var route by rememberSaveable { mutableStateOf("home") }
                        val parts = route.split("/")
                        BackHandler(route != "home") {
                            audio.release()
                            route = when (parts[0]) {
                                "lesson" -> "unit/${parts[1]}"
                                "unit" -> "units"
                                else -> "home"
                            }
                        }
                        val unit = parts.getOrNull(1)?.toInt()?.let { id -> units.first { it.id == id } }
                        when (parts[0]) {
                            "units" -> UnitsScreen(units) { route = "unit/$it" }
                            "unit" -> LessonsScreen(unit!!, store) { route = "lesson/${unit.id}/$it" }
                            "lesson" -> {
                                val lesson = remember(route) { unit!!.lessons.first { it.id == parts[2] } }
                                LessonScreen(lesson, store, audio) { audio.release(); route = "unit/${parts[1]}" }
                            }
                            else -> HomeScreen { route = "units" }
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
