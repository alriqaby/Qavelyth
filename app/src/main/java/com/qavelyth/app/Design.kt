package com.qavelyth.app

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** The shared measurements. Screens take them from here instead of choosing their own. */
object Space {
    val small = 8.dp
    val gap = 12.dp
    val screen = 16.dp
    val corner = 20.dp
    val button = 52.dp
}

@Composable
fun SectionTitle(text: String) = Text(
    text,
    Modifier.padding(top = 4.dp),
    style = MaterialTheme.typography.titleMedium,
    fontWeight = FontWeight.Bold,
)

@Composable
fun MainButton(text: String, modifier: Modifier = Modifier.fillMaxWidth(), enabled: Boolean = true, onClick: () -> Unit) =
    Button(onClick, modifier.height(Space.button), enabled = enabled) { Text(text) }

@Composable
fun Meter(done: Int, total: Int) = LinearProgressIndicator(
    progress = { if (total == 0) 0f else done.toFloat() / total },
    modifier = Modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.secondary,
    trackColor = MaterialTheme.colorScheme.outlineVariant,
    drawStopIndicator = {},
)
