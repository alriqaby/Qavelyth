package com.qavelyth.app

import android.content.Context
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextDirection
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

/** Free writing. It is self-assessed and never scored. The text stays on the device. */
@Composable
fun WritingTask(lessonId: String, step: JSONObject, onComplete: (Boolean) -> Unit = {}) {
    val context = LocalContext.current
    val saved = remember { context.getSharedPreferences("writing", Context.MODE_PRIVATE) }
    var text by rememberSaveable { mutableStateOf(saved.getString(lessonId, "").orEmpty()) }
    var checked by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    val complete = writingComplete(text, step.getInt("minSentences"))
    LaunchedEffect(complete) { onComplete(complete) }

    Panel(color = colors.primaryContainer) {
        Text(step.getString("ar"), color = colors.onPrimaryContainer)
    }
    English {
        Panel {
            step.getJSONArray("starters").strings().forEach { Text(it, color = colors.onSurfaceVariant) }
            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it
                    checked = false
                    saved.edit().putString(lessonId, it).apply()
                },
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                textStyle = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Ltr),
            )
        }
    }
    TextButton(onClick = { checked = true }, enabled = text.isNotBlank()) { Text("افحص كتابتي") }
    if (checked) {
        val problems = writingProblems(text, step.getInt("minSentences"))
        Panel(color = if (problems.isEmpty()) GoodBg else BadBg) {
            if (problems.isEmpty()) Text("الشكل العام سليم ✓", color = Good)
            problems.forEach { Text(it, color = Bad) }
        }
        Text("هذا الفحص للشكل فقط، ولا يصحح القواعد أو المعنى. قارن بالنموذج:", color = colors.onSurfaceVariant)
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
