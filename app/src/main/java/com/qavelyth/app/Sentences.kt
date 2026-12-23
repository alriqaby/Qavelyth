package com.qavelyth.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable
fun ListenButtons(id: String, audio: AudioPlayer) {
    var failed by remember(id) { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { failed = !audio.play(id, 0.75f) }) { Text("ببطء") }
        Surface(
            onClick = { failed = !audio.play(id) },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Icon(
                painterResource(R.drawable.ic_speaker), "استمع",
                Modifier.padding(11.dp).size(22.dp), MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
    if (failed) Text("تعذر تشغيل الصوت", color = MaterialTheme.colorScheme.error)
}

/** Arabic placed inside a left-to-right card: reads right to left, lines up under the English. */
@Composable
fun Translation(text: String, style: TextStyle = MaterialTheme.typography.bodyLarge) = Text(
    text,
    Modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    style = style.copy(textDirection = TextDirection.Rtl, textAlign = TextAlign.Left),
)

@Composable
private fun highlighted(text: String, words: List<String>): AnnotatedString {
    if (words.isEmpty()) return AnnotatedString(text)
    val pattern = words.joinToString("|") { if (it.startsWith("'")) Regex.escape(it) else "\\b${Regex.escape(it)}\\b" }
    val style = SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    return buildAnnotatedString {
        var from = 0
        Regex(pattern).findAll(text).forEach {
            append(text.substring(from, it.range.first))
            withStyle(style) { append(it.value) }
            from = it.range.last + 1
        }
        append(text.substring(from))
    }
}

/** English with its translation underneath and the listen buttons beside it. */
@Composable
private fun Line(s: JSONObject, translate: Boolean, audio: AudioPlayer, big: Boolean, mark: List<String>) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    highlighted(s.getString("en"), mark),
                    style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                    fontWeight = if (big) FontWeight.Bold else FontWeight.Medium,
                )
                s.optString("pos").takeIf { it.isNotEmpty() }?.let { Chip(it) }
            }
            if (translate) Translation(s.getString("ar"))
        }
        ListenButtons(s.getString("audio"), audio)
    }
}

/** A vocabulary word or a model sentence. */
@Composable
fun SentenceCard(s: JSONObject, translate: Boolean, audio: AudioPlayer, mark: List<String> = emptyList()) {
    English {
        Panel {
            val word = s.has("pos")
            Line(s, translate, audio, word, mark)
            s.optJSONObject("example")?.let {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Line(it, translate, audio, false, mark)
            }
        }
    }
}

/** A chat bubble. The two speakers sit on opposite sides. */
@Composable
fun DialogueBubble(s: JSONObject, translate: Boolean, audio: AudioPlayer) {
    val second = s.getString("voice") == "male"
    val colors = MaterialTheme.colorScheme
    English {
        Panel(
            Modifier.padding(start = if (second) 32.dp else 0.dp, end = if (second) 0.dp else 32.dp),
            color = if (second) colors.secondaryContainer else colors.surface,
        ) {
            Text(
                s.getString("speaker"),
                color = colors.secondary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge,
            )
            Text(s.getString("en"), style = MaterialTheme.typography.titleMedium)
            if (translate) Translation(s.getString("ar"))
            ListenButtons(s.getString("audio"), audio)
        }
    }
}
