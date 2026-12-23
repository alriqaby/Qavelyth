package com.qavelyth.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable
private fun English(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content = content)

@Composable
private fun ListenButtons(id: String, audio: AudioPlayer) {
    var failed by remember(id) { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { failed = !audio.play(id) }) { Text("▶ استمع") }
        TextButton(onClick = { failed = !audio.play(id, 0.75f) }) { Text("ببطء") }
    }
    if (failed) Text("تعذر تشغيل الصوت", color = MaterialTheme.colorScheme.error)
}

@Composable
private fun Sentence(s: JSONObject, translate: Boolean, audio: AudioPlayer) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            English {
                Column(Modifier.fillMaxWidth()) {
                    s.optString("speaker").takeIf { it.isNotEmpty() }?.let {
                        Text(it, color = MaterialTheme.colorScheme.secondary)
                    }
                    Text(s.getString("en"), style = MaterialTheme.typography.titleLarge)
                }
            }
            if (translate) Text(s.getString("ar"))
            s.optString("pos").takeIf { it.isNotEmpty() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            ListenButtons(s.getString("audio"), audio)
            s.optJSONObject("example")?.let { Sentence(it, translate, audio) }
        }
    }
}

/** One question. [onAnswer] is called once, with whether the first answer was right. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Question(q: JSONObject, audio: AudioPlayer, onAnswer: (Boolean) -> Unit) {
    var result by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var picked by rememberSaveable { mutableStateOf(listOf<Int>()) }
    fun answer(correct: Boolean) {
        result = correct
        onAnswer(correct)
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(q.getString("prompt"), style = MaterialTheme.typography.titleMedium)
            q.optString("audio").takeIf { it.isNotEmpty() }?.let { ListenButtons(it, audio) }
            if (q.getString("type") == "choice") {
                q.getJSONArray("options").strings().forEachIndexed { i, option ->
                    OutlinedButton(
                        onClick = { answer(i == q.getInt("answer")) },
                        enabled = result == null,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(option) }
                }
            } else {
                val words = q.getString("answer").split(" ")
                // A fixed shuffle (alphabetical) keeps the order stable after rotation.
                val shuffled = words.indices.sortedBy { words[it].lowercase() }
                English {
                    Column {
                        Text(picked.joinToString(" ") { words[it] }, style = MaterialTheme.typography.titleLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            shuffled.forEach { i ->
                                OutlinedButton(
                                    onClick = {
                                        picked = picked + i
                                        if (picked.size == words.size) answer(picked.map { words[it] } == words)
                                    },
                                    enabled = i !in picked && result == null,
                                ) { Text(words[i]) }
                            }
                        }
                        if (result == null && picked.isNotEmpty()) {
                            TextButton(onClick = { picked = emptyList() }) { Text("Clear") }
                        }
                    }
                }
            }
            result?.let { ok ->
                val right = if (q.getString("type") == "choice") {
                    q.getJSONArray("options").getString(q.getInt("answer"))
                } else {
                    q.getString("answer")
                }
                Text(
                    if (ok) "✓ إجابة صحيحة" else "✗ الإجابة الصحيحة: $right",
                    color = if (ok) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold,
                )
                q.optString("why").takeIf { it.isNotEmpty() }?.let { Text(it) }
            }
        }
    }
}

@Composable
fun LessonScreen(lesson: Lesson, store: ProgressStore, audio: AudioPlayer, finish: () -> Unit) {
    var progress by remember { mutableStateOf(store.get(lesson.id)) }
    var translate by rememberSaveable { mutableStateOf(true) }
    var answered by rememberSaveable { mutableStateOf(0) }
    var correct by rememberSaveable { mutableStateOf(0) }
    var attempt by rememberSaveable { mutableStateOf(0) }
    val index = progress.step.coerceIn(0, lesson.steps.lastIndex)
    val step = lesson.steps[index]
    val type = step.getString("type")

    fun save(next: Progress) {
        progress = next
        store.save(lesson.id, next)
    }

    fun go(target: Int) {
        audio.release()
        answered = 0
        correct = 0
        save(progress.copy(step = target))
    }

    key(index, attempt) {
        Page(step.getString("title")) {
            LinearProgressIndicator(progress = { (index + 1f) / lesson.steps.size }, modifier = Modifier.fillMaxWidth())
            Text("الخطوة ${index + 1} من ${lesson.steps.size}", Modifier.testTag("step_label"))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(translate, { translate = it })
                Text("إظهار الترجمة")
            }
            step.optString("ar").takeIf { it.isNotEmpty() }?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            listOf("items", "examples", "lines").forEach { field ->
                step.optJSONArray(field)?.map { it }?.forEach { Sentence(it, translate, audio) }
            }
            val questions = step.optJSONArray("questions")?.map { it }.orEmpty()
            questions.forEach { q ->
                Question(q, audio) { ok ->
                    answered++
                    if (ok) correct++
                    if (type == "quiz" && answered == questions.size) {
                        val score = correct * 100 / questions.size
                        save(progress.copy(bestScore = maxOf(score, progress.bestScore ?: 0)))
                    }
                }
            }
            val quizDone = type == "quiz" && answered == questions.size
            if (quizDone) {
                val score = correct * 100 / questions.size
                Text("نتيجتك: $score%", style = MaterialTheme.typography.titleLarge)
                if (score < ExamRules.SKILL_MIN) Text("تحتاج ${ExamRules.SKILL_MIN}% على الأقل. راجع الدرس وأعد المحاولة.")
                TextButton(onClick = { answered = 0; correct = 0; attempt++ }) { Text("إعادة الاختبار") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (index < lesson.steps.lastIndex) {
                    val passed = type != "quiz" || (progress.bestScore ?: 0) >= ExamRules.SKILL_MIN
                    Button(onClick = { go(index + 1) }, enabled = passed, modifier = Modifier.testTag("next")) {
                        Text("التالي")
                    }
                } else {
                    Button(onClick = {
                        save(progress.copy(step = 0, completed = true))
                        finish()
                    }) { Text("إنهاء الدرس") }
                }
                if (index > 0) OutlinedButton(onClick = { go(index - 1) }) { Text("السابق") }
            }
        }
    }
}
