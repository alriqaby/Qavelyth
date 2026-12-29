package com.qavelyth.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable
private fun Choice(
    text: String,
    enabled: Boolean,
    background: Color,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = background,
        contentColor = color,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Text(
            text,
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            textAlign = TextAlign.Center,
            // English options keep their full stop at the end inside the right-to-left screen.
            style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Content),
        )
    }
}

/** One question. [onAnswer] is called once, with whether the first answer was right. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Question(q: JSONObject, audio: AudioPlayer, exam: Boolean = false, onAnswer: (Boolean, String) -> Unit) {
    var result by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var chosen by rememberSaveable { mutableStateOf(-1) }
    var picked by rememberSaveable { mutableStateOf(listOf<Int>()) }
    val colors = MaterialTheme.colorScheme
    fun answer(correct: Boolean, given: String) {
        result = correct
        onAnswer(correct, given)
    }
    Panel {
        Text(q.getString("prompt"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        q.optString("show").takeIf { it.isNotEmpty() }?.let {
            English { Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall) }
        }
        q.optString("audio").takeIf { it.isNotEmpty() }?.let { ListenButtons(it, audio) }
        if (q.getString("type") == "choice") {
            val correct = q.getInt("answer")
            q.getJSONArray("options").strings().forEachIndexed { i, option ->
                val answered = result != null
                val background = when {
                    exam && answered && i == chosen -> colors.primaryContainer
                    exam -> colors.surface
                    answered && i == correct -> GoodBg
                    answered && i == chosen -> BadBg
                    else -> colors.surface
                }
                val color = when {
                    exam -> colors.onSurface
                    answered && i == correct -> Good
                    answered && i == chosen -> Bad
                    else -> colors.onSurface
                }
                Choice(option, !answered, background, color, Modifier.fillMaxWidth()) {
                    chosen = i
                    answer(i == correct, option)
                }
            }
        } else {
            val words = q.getString("answer").split(" ")
            // A fixed shuffle (alphabetical) keeps the order stable after rotation.
            val shuffled = words.indices.sortedBy { words[it].lowercase() }
            English {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // The sentence being built: tapping a word sends it back without touching the rest.
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = colors.background) {
                        if (picked.isEmpty()) {
                            Text("…", Modifier.padding(14.dp), style = MaterialTheme.typography.titleLarge)
                        } else {
                            FlowRow(
                                Modifier.padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                picked.forEach { i ->
                                    Choice(
                                        words[i], result == null, colors.surface, colors.onSurface,
                                        Modifier.testTag("placed_$i"),
                                    ) { picked = picked - i }
                                }
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        shuffled.forEach { i ->
                            val free = i !in picked
                            Choice(
                                words[i], free && result == null,
                                if (free) colors.primaryContainer else colors.background,
                                if (free) colors.onPrimaryContainer else colors.outline,
                                Modifier.testTag("pool_$i"),
                            ) { picked = picked + i }
                        }
                    }
                }
            }
            if (result == null) {
                MainButton("تحقق", enabled = picked.size == words.size) {
                    val built = picked.map { words[it] }
                    val sentence = built.joinToString(" ")
                    val also = q.optJSONArray("also")?.strings().orEmpty()
                    answer(built == words || sentence in also, sentence)
                }
                if (picked.isNotEmpty()) TextButton(onClick = { picked = emptyList() }) { Text("مسح") }
            }
        }
        result?.takeUnless { exam }?.let { ok ->
            val right = if (q.getString("type") == "choice") {
                q.getJSONArray("options").getString(q.getInt("answer"))
            } else {
                q.getString("answer")
            }
            Text(
                if (ok) "✓ إجابة صحيحة" else "✗ الإجابة الصحيحة: $right",
                color = if (ok) Good else Bad,
                fontWeight = FontWeight.Bold,
            )
            q.optString("why").takeIf { it.isNotEmpty() }?.let { Text(it, color = colors.onSurfaceVariant) }
        }
    }
}
