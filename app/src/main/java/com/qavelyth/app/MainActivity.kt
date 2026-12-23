package com.qavelyth.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private const val SAMPLE = "Hello! My name is Sara. Nice to meet you."

class MainActivity : ComponentActivity() {
    private var status by mutableStateOf("جارٍ فحص النطق…")
    private lateinit var speaker: Speaker

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        speaker = Speaker(this) { status = it }
        setContent {
            val colors = if (isSystemInDarkTheme()) {
                darkColorScheme(primary = Color(0xFF6FD6C6))
            } else {
                lightColorScheme(primary = Color(0xFF0F6E63))
            }
            MaterialTheme(colorScheme = colors) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(Modifier.fillMaxSize()) {
                        Home(status) { speaker.speak(SAMPLE, it) }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        speaker.release()
        super.onDestroy()
    }
}

@Composable
private fun Home(status: String, speak: (Float) -> Unit) {
    Column(
        Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Qavelyth", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("نسخة تجريبية 0.1.0 لاختبار التثبيت والعرض والنطق. الدروس لم تُضف بعد.")
        listOf("A1 — مبتدئ", "A2 — أساسي", "B1 — متوسط", "B2 — فوق المتوسط").forEach {
            Card(Modifier.fillMaxWidth()) {
                Text(it, Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium)
            }
        }
        Text("اختبار النطق", style = MaterialTheme.typography.titleLarge)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(SAMPLE, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { speak(1.0f) }) { Text("استمع") }
            OutlinedButton(onClick = { speak(0.65f) }) { Text("ببطء") }
        }
        Text(status, style = MaterialTheme.typography.bodyMedium)
    }
}
