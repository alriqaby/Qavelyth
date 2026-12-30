package com.qavelyth.app

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Translate short Arabic texts line by line. A line is settled when it is right, or when the learner has
 * asked to see the model; the step is complete when every line is settled. Never scored.
 */
@Composable
fun TranslationTask(lessonId: String, step: JSONObject, onComplete: (Boolean) -> Unit) {
    val texts = step.getJSONArray("texts").map { it }
    var settled by remember { mutableStateOf(emptySet<String>()) }
    val total = texts.sumOf { it.getJSONArray("rows").length() }
    LaunchedEffect(settled) { onComplete(settled.size == total) }

    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(step.getString("ar"), color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
    texts.forEachIndexed { t, text ->
        TranslationText("$lessonId:$t", t, text) { settled = settled + it }
    }
}

@Composable
private fun TranslationText(id: String, index: Int, text: JSONObject, report: (String) -> Unit) {
    val focus = LocalFocusManager.current
    var round by rememberSaveable { mutableStateOf(0) }
    Text(text.getString("title"), style = MaterialTheme.typography.titleMedium)
    text.getJSONArray("rows").map { it }.forEachIndexed { i, row ->
        TranslationRow("$id:$i", "${index}_$i", row, round, report)
    }
    Button(
        onClick = {
            round++
            focus.clearFocus() // closes the keyboard, which would cover the results
        },
        modifier = Modifier.fillMaxWidth().testTag("check_$index"),
    ) { Text("تحقق") }
}

@Composable
private fun TranslationRow(key: String, tag: String, row: JSONObject, round: Int, report: (String) -> Unit) {
    val context = LocalContext.current
    val saved = remember { context.getSharedPreferences("writing", Context.MODE_PRIVATE) }
    var typed by rememberSaveable { mutableStateOf(saved.getString(key, "").orEmpty()) }
    var verdictRound by rememberSaveable { mutableStateOf(0) }
    var edited by rememberSaveable { mutableStateOf(false) }
    var revealed by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    // A new press of "check" shows results again for every line, edited or not.
    LaunchedEffect(round) {
        if (round > verdictRound) {
            verdictRound = round
            edited = false
        }
    }
    val verdict = remember(typed, verdictRound, edited) {
        if (verdictRound == 0 || edited || typed.isBlank()) null
        else checkTranslation(typed, row.getJSONArray("accept").strings())
    }
    val resolved = revealed || verdict is Verdict.Right
    // The offline spelling and grammar check explains what the comparison can only point at.
    var hints by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(verdict) {
        hints = if (verdict == null || verdict is Verdict.Right) emptyList()
        else withContext(Dispatchers.Default) { Speller.get(context).check(typed).map { it.message } }
    }
    // Once settled a line stays settled while the learner keeps polishing it.
    LaunchedEffect(resolved) { if (resolved) report(key) }

    Panel {
        Text(row.getString("ar"), style = MaterialTheme.typography.titleMedium)
        English {
            OutlinedTextField(
                value = typed,
                onValueChange = {
                    typed = it
                    edited = true
                    saved.edit().putString(key, it).apply()
                },
                modifier = Modifier.fillMaxWidth().testTag("line_$tag"),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    keyboardType = KeyboardType.Text,
                    autoCorrectEnabled = false, // the phone must not fix the spelling being practised
                ),
                textStyle = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Ltr),
            )
        }
        if (round > 0 && typed.isBlank() && !revealed) Text("اكتب ترجمة هذا السطر.", color = colors.onSurfaceVariant)
        when (verdict) {
            is Verdict.Right -> {
                Text("صحيح ✓", Modifier.testTag("right_$tag"), color = Good)
                verdict.notes.forEach { Text(it, color = colors.onSurfaceVariant) }
            }
            is Verdict.Close -> verdict.problems.forEach { Text(it, color = Bad) }
            Verdict.Different -> Text("جوابك مختلف عن النموذج. حاول مرة ثانية أو أظهر النموذج وقارن.", color = Bad)
            null -> {}
        }
        hints.forEachIndexed { i, hint ->
            Text(hint, Modifier.testTag("hint_${tag}_$i"), color = colors.onSurfaceVariant)
        }
        if (round > 0 && verdict !is Verdict.Right) {
            if (revealed) {
                English { Text(row.getString("model"), style = MaterialTheme.typography.titleMedium, color = Good) }
            } else {
                TextButton(onClick = { revealed = true }, modifier = Modifier.testTag("model_$tag")) {
                    Text("أظهر النموذج")
                }
            }
        }
    }
}
