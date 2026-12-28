package com.qavelyth.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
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

/** The rule in four parts, one at a time: explanation, table, common mistakes, examples. */
@Composable
fun GrammarRule(step: JSONObject, translate: Boolean, examples: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var tab by rememberSaveable { mutableStateOf(0) }
    Panel(color = colors.primaryContainer) {
        Text(step.getString("intro"), color = colors.onPrimaryContainer, style = MaterialTheme.typography.bodyLarge)
    }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("الشرح", "القاعدة", "أخطاء", "أمثلة").forEachIndexed { i, label ->
            FilterChip(tab == i, { tab = i }, { Text(label) }, Modifier.testTag("grammar_tab_$i"))
        }
    }

    if (tab == 0) Panel {
        step.getJSONArray("explain").map { it }.forEachIndexed { i, part ->
            if (i > 0) HorizontalDivider(color = colors.outlineVariant)
            Text(part.getString("title"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Text(part.getString("text"), style = MaterialTheme.typography.bodyLarge)
        }
    }

    if (tab == 1) {
        Heading(step.optString("rulesTitle", "القاعدة"))
        val joiner = step.optString("joiner", "+")
        English {
            Panel {
                step.getJSONArray("rules").map { it }.forEachIndexed { i, rule ->
                    if (i > 0) HorizontalDivider(color = colors.outlineVariant)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Word(rule.getString("subject"), colors.secondaryContainer, colors.onSecondaryContainer)
                        Text(joiner, color = colors.onSurfaceVariant, style = MaterialTheme.typography.titleLarge)
                        Word(rule.getString("verb"), colors.primary, colors.onPrimary)
                        Column(Modifier.weight(1f)) {
                            Text(rule.getString("example"), style = MaterialTheme.typography.bodyMedium)
                            if (translate) Translation(rule.getString("ar"), MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        step.optJSONArray("shortForms")?.let { pairs ->
            Heading(step.optString("shortTitle", "الاختصار في الكلام"))
            English {
                Panel {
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
            step.optString("shortNote").takeIf { it.isNotEmpty() }?.let { Text(it, color = colors.onSurfaceVariant) }
        }
    }

    if (tab == 2) {
        Heading("أخطاء شائعة")
        step.getJSONArray("mistakes").map { it }.forEach { mistake ->
            English {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Verdict("✗", mistake.getString("wrong"), BadBg, Bad)
                    Verdict("✓", mistake.getString("right"), GoodBg, Good)
                }
            }
            Text(mistake.getString("note"), color = colors.onSurfaceVariant)
        }
    }

    if (tab == 3) examples()
}

/** The whole of a rule on one card: every form, before the lessons take them one at a time. */
@Composable
fun RuleOverview(rule: JSONObject, translate: Boolean) {
    val colors = MaterialTheme.colorScheme
    Panel(Modifier.testTag("rule_overview"), border = colors.primary) {
        Text(rule.getString("title"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(rule.getString("text"))
    }
    rule.getJSONArray("rows").map { it }.forEach { row ->
        Panel {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(row.getString("subject"), fontWeight = FontWeight.Bold)
                Text(row.getString("form"), color = colors.primary, fontWeight = FontWeight.Bold)
            }
            English {
                Text(row.getString("example"), style = MaterialTheme.typography.titleMedium)
                if (translate) Translation(row.getString("ar"))
            }
        }
    }
    Text(rule.getString("later"), color = colors.onSurfaceVariant)
}
