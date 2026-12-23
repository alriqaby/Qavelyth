package com.qavelyth.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable
fun Heading(text: String) = Text(
    text,
    Modifier.padding(top = 4.dp),
    style = MaterialTheme.typography.titleMedium,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.primary,
)

@Composable
private fun Word(text: String, background: Color, color: Color) = Text(
    text,
    Modifier.background(background, RoundedCornerShape(12.dp)).padding(horizontal = 16.dp, vertical = 6.dp),
    color = color,
    style = MaterialTheme.typography.headlineSmall,
    fontWeight = FontWeight.Bold,
)

@Composable
private fun Verdict(mark: String, sentence: String, background: Color, color: Color) {
    Row(
        Modifier.fillMaxWidth().background(background, RoundedCornerShape(14.dp)).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(mark, color = color, fontWeight = FontWeight.Bold)
        Text(sentence, color = color, style = MaterialTheme.typography.titleMedium)
    }
}

/** The rule as separate blocks: idea, table, short forms, common mistake. */
@Composable
fun GrammarRule(step: JSONObject, translate: Boolean) {
    val colors = MaterialTheme.colorScheme
    Panel(color = colors.primaryContainer) {
        Text(step.getString("intro"), color = colors.onPrimaryContainer, style = MaterialTheme.typography.bodyLarge)
    }

    Heading("القاعدة")
    English {
        Panel {
            step.getJSONArray("rules").map { it }.forEachIndexed { i, rule ->
                if (i > 0) HorizontalDivider(color = colors.outlineVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Word(rule.getString("subject"), colors.secondaryContainer, colors.onSecondaryContainer)
                    Text("+", color = colors.onSurfaceVariant, style = MaterialTheme.typography.titleLarge)
                    Word(rule.getString("verb"), colors.primary, colors.onPrimary)
                    Column(Modifier.weight(1f)) {
                        Text(rule.getString("example"), style = MaterialTheme.typography.bodyMedium)
                        if (translate) Translation(rule.getString("ar"), MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }

    Heading("الاختصار في الكلام")
    English {
        Panel {
            val pairs = step.getJSONArray("short")
            repeat(pairs.length()) { i ->
                val pair = pairs.getJSONArray(i).strings()
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(pair[0], Modifier.width(110.dp), style = MaterialTheme.typography.titleMedium)
                    Text("→", color = colors.onSurfaceVariant)
                    Text(pair[1], color = colors.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }

    Heading("خطأ شائع")
    val mistake = step.getJSONObject("mistake")
    English {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Verdict("✗", mistake.getString("wrong"), BadBg, Bad)
            Verdict("✓", mistake.getString("right"), GoodBg, Good)
        }
    }
    Text(mistake.getString("note"), color = colors.onSurfaceVariant)
}
