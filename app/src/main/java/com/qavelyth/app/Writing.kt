package com.qavelyth.app

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

private fun sentences(text: String): List<String> =
    Regex("[^.!?]+[.!?]?").findAll(text).map { it.value.trim() }.filter { it.isNotEmpty() }.toList()

/** Enough to move on in a lesson: the asked number of sentences, written in English letters. */
fun writingComplete(text: String, minSentences: Int): Boolean =
    sentences(text).count { s -> s.any { it in 'a'..'z' || it in 'A'..'Z' } } >= minSentences

/** Simple checks a phone can do reliably. They do not judge grammar or meaning. */
fun writingProblems(text: String, minSentences: Int): List<String> {
    val sentences = sentences(text)
    return buildList {
        if (sentences.size < minSentences) add("اكتب $minSentences جمل على الأقل.")
        if (sentences.any { it.first().isLowerCase() }) add("ابدأ كل جملة بحرف كبير.")
        if (sentences.any { it.last() !in ".!?" }) add("أنهِ كل جملة بنقطة.")
        if (Regex("\\bi\\b").containsMatchIn(text)) add("الضمير I يُكتب بحرف كبير.")
    }
}

/** What the offline checker noticed. Tapping a suggestion puts it into the text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Spelling(text: String, notes: List<Note>?, write: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    when {
        notes == null -> Text("أفحص الإملاء…", color = colors.onSurfaceVariant)
        notes.isEmpty() -> Panel(color = GoodBg) {
            Text("لم أجد أخطاء إملائية ✓", Modifier.testTag("spell_ok"), color = Good)
        }
        else -> Panel(color = BadBg) {
            Text("راجع هذه (${notes.size}):", Modifier.testTag("spell_notes"), color = Bad)
            notes.take(10).forEach { note ->
                Text(note.message, color = Bad)
                English {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        note.fixes.forEach { fix ->
                            OutlinedButton(
                                onClick = { write(text.replaceRange(note.start, note.end, fix)) },
                                modifier = Modifier.testTag("fix"),
                            ) { Text(fix.ifEmpty { "✕ ${text.substring(note.start, note.end).trim()}" }) }
                        }
                    }
                }
            }
        }
    }
}

/** Free writing. It is self-assessed and never scored. The text stays on the device. */
@Composable
fun WritingTask(lessonId: String, step: JSONObject, onComplete: (Boolean) -> Unit = {}) {
    val context = LocalContext.current
    val saved = remember { context.getSharedPreferences("writing", Context.MODE_PRIVATE) }
    var text by rememberSaveable { mutableStateOf(saved.getString(lessonId, "").orEmpty()) }
    var checked by rememberSaveable { mutableStateOf(false) }
    var notes by remember { mutableStateOf<List<Note>?>(null) }
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current

    val complete = writingComplete(text, step.getInt("minSentences"))
    LaunchedEffect(complete) { onComplete(complete) }

    fun write(new: String) {
        text = new
        notes = null
        saved.edit().putString(lessonId, new).apply()
    }
    LaunchedEffect(checked, text) {
        if (checked) notes = withContext(Dispatchers.Default) { Speller.get(context).check(text) }
    }

    Panel(color = colors.primaryContainer) {
        Text(step.getString("ar"), color = colors.onPrimaryContainer)
    }
    English {
        Panel {
            step.getJSONArray("starters").strings().forEach { Text(it, color = colors.onSurfaceVariant) }
            OutlinedTextField(
                value = text,
                onValueChange = {
                    checked = false
                    write(it)
                },
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                textStyle = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Ltr),
            )
        }
    }
    TextButton(
        onClick = {
            checked = true
            focus.clearFocus() // closes the keyboard, which would cover the result
        },
        enabled = text.isNotBlank(),
    ) { Text("افحص كتابتي") }
    if (checked) {
        val problems = writingProblems(text, step.getInt("minSentences"))
        Panel(color = if (problems.isEmpty()) GoodBg else BadBg) {
            if (problems.isEmpty()) Text("الشكل العام سليم ✓", color = Good)
            problems.forEach { Text(it, color = Bad) }
        }
        Spelling(text, notes, ::write)
        Text(
            "الفحص يعرف الإملاء وبعض أخطاء القواعد الشائعة، ولا يفهم المعنى. قارن بالنموذج:",
            color = colors.onSurfaceVariant,
        )
        English { Panel { Text(step.getString("model"), style = MaterialTheme.typography.titleMedium) } }
        Panel {
            Text("قيّم نفسك", style = MaterialTheme.typography.titleSmall)
            step.getJSONArray("checks").strings().forEachIndexed { i, item ->
                var done by rememberSaveable { mutableStateOf(false) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(done, { done = it })
                    Text(item)
                }
            }
        }
    }
}
