package com.qavelyth.app

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import org.json.JSONObject

fun listeningStore(context: Context) = context.getSharedPreferences("listening", Context.MODE_PRIVATE)

/** A unit's conversation opens once all of its lessons are done, so every word in it was met. */
@Composable
fun ListeningListScreen(tasks: List<JSONObject>, units: List<CourseUnit>, course: Course, back: () -> Unit, open: (Int) -> Unit) =
    Page("تدريب الاستماع", back) {
        val completed = remember { course.completed() }
        val store = listeningStore(LocalContext.current)
        Text(
            "محادثة أطول لكل وحدة: استمع وأجب، ثم اقرأ النص. تُفتح بعد إكمال دروس الوحدة.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        tasks.forEach { task ->
            val number = task.getInt("unit")
            val unit = units.first { it.id == number }
            val ready = unit.lessons.all { it.id in completed }
            val best = store.getInt("unit_$number", -1)
            Panel(Modifier.testTag("listen_$number"), onClick = if (ready) ({ open(number) }) else null) {
                Text(task.getString("title"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    when {
                        !ready -> "🔒 أكمل دروس الوحدة $number"
                        best < 0 -> "الوحدة $number · جاهزة"
                        else -> "الوحدة $number · أفضل نتيجة $best%"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (ready && best >= ExamRules.SKILL_MIN) Good else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

/** The text stays hidden until every question is answered: the ear does the work first. */
@Composable
fun ListeningScreen(task: JSONObject, audio: AudioPlayer, back: () -> Unit) {
    val store = listeningStore(LocalContext.current)
    var attempt by rememberSaveable { mutableStateOf(0) }
    var answered by rememberSaveable(attempt) { mutableStateOf(0) }
    var right by rememberSaveable(attempt) { mutableStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    val lines = remember { task.getJSONArray("lines").map { it } }
    val questions = remember { task.getJSONArray("questions").map { it } }
    val done = answered == questions.size
    DisposableEffect(Unit) { onDispose { audio.release() } }

    Page(task.getString("title"), back) {
        Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text("استمع للمحادثة كاملة، وأعدها كما تريد.", color = MaterialTheme.colorScheme.onPrimaryContainer)
            Row(horizontalArrangement = Arrangement.spacedBy(Space.small)) {
                MainButton("استمع", Modifier.weight(1f).testTag("play_all")) {
                    failed = !audio.playAll(lines.map { it.getString("audio") })
                }
                OutlinedButton({ failed = !audio.playAll(lines.map { it.getString("audio") }, 0.75f) }) { Text("ببطء") }
                OutlinedButton({ audio.release() }) { Text("إيقاف") }
            }
            if (failed) Text("تعذر تشغيل الصوت", color = MaterialTheme.colorScheme.error)
        }
        questions.forEachIndexed { i, question ->
            key(attempt, i) {
                Question(question, audio) { ok, _ ->
                    if (ok) right++
                    answered++
                    if (answered == questions.size) {
                        val key = "unit_${task.getInt("unit")}"
                        val score = right * 100 / questions.size
                        store.edit().putInt(key, maxOf(score, store.getInt(key, 0))).apply()
                    }
                }
            }
        }
        if (done) {
            Panel {
                Text("نتيجتك: $right من ${questions.size}", style = MaterialTheme.typography.titleLarge)
                OutlinedButton({ audio.release(); attempt++ }, Modifier.fillMaxWidth()) { Text("أعد المحاولة") }
            }
            SectionTitle("نص المحادثة")
            lines.forEach {
                DialogueBubble(it, true, audio, it.getString("speaker") != lines.first().getString("speaker"))
            }
        }
    }
}
