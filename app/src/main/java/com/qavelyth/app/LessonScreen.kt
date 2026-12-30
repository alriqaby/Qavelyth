package com.qavelyth.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
private fun Steps(current: Int, total: Int) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        repeat(total) { i ->
            val color = if (i <= current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            Box(Modifier.weight(1f).height(6.dp).background(color, RoundedCornerShape(50)))
        }
    }
    Text(
        "الخطوة ${current + 1} من $total",
        Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp).testTag("step_label"),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun LessonScreen(lesson: Lesson, topics: List<Topic>, course: Course, audio: AudioPlayer, showTranslation: Boolean, finish: () -> Unit) {
    val context = LocalContext.current
    var progress by remember { mutableStateOf(course.get(lesson.id)) }
    // Steps already passed stay free to move through; only new ones have to be earned.
    var furthest by rememberSaveable { mutableStateOf(progress.step) }
    var written by remember { mutableStateOf(false) }
    var translate by rememberSaveable { mutableStateOf(showTranslation) }
    var answered by rememberSaveable { mutableStateOf(0) }
    var correct by rememberSaveable { mutableStateOf(0) }
    var attempt by rememberSaveable { mutableStateOf(0) }
    val index = progress.step.coerceIn(0, lesson.steps.lastIndex)
    val step = lesson.steps[index]
    val type = step.getString("type")

    fun save(next: Progress) {
        progress = next
        course.save(lesson.id, next)
    }

    fun go(target: Int) {
        audio.release()
        answered = 0
        correct = 0
        written = false
        furthest = maxOf(furthest, target)
        save(progress.copy(step = target))
    }

    key(index, attempt) {
        val questions = step.optJSONArray("questions")?.map { it }.orEmpty()
        val earned = progress.completed || index < furthest
        // What still has to be done on this step, or null when the learner may go on.
        val needed = when {
            type == "quiz" && (progress.bestScore ?: 0) < ExamRules.SKILL_MIN ->
                "تحتاج ${ExamRules.SKILL_MIN}% على الأقل في الاختبار."
            earned -> null
            index == lesson.steps.lastIndex && (progress.bestScore ?: 0) < ExamRules.SKILL_MIN ->
                "ارجع إلى اختبار الدرس وانجح فيه أولاً."
            (type == "practice" || type == "story") && answered < questions.size -> "أجب عن كل الأسئلة للمتابعة."
            type == "writing" && !written -> "ترجم كل سطر للمتابعة، أو أظهر نموذجه."
            else -> null
        }
        Page(
            title = step.getString("title"),
            back = finish,
            action = { FilterChip(translate, { translate = !translate }, { Text("الترجمة") }) },
            below = { Steps(index, lesson.steps.size) },
            bottom = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    needed?.let {
                        Text(
                            it,
                            Modifier.testTag("needed"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (index > 0) {
                            OutlinedButton(
                                onClick = { go(index - 1) },
                                Modifier.height(52.dp),
                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                            ) { Text("السابق") }
                        }
                        val main = Modifier.weight(1f).height(52.dp)
                        if (index < lesson.steps.lastIndex) {
                            Button(onClick = { go(index + 1) }, main.testTag("next"), enabled = needed == null) {
                                Text("التالي")
                            }
                        } else {
                            Button(
                                onClick = {
                                    save(progress.copy(step = 0, completed = true))
                                    recordStudy(context)
                                    finish()
                                },
                                main.testTag("finish"),
                                enabled = needed == null,
                            ) { Text("إنهاء الدرس") }
                        }
                    }
                }
            },
        ) {
            step.optJSONArray("points")?.strings()?.let { points ->
                Panel {
                    if (type == "text") Text("بعد هذا الدرس تقدر:", fontWeight = FontWeight.Bold)
                    points.forEach {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Badge(GoodBg, 28) { Icon(painterResource(R.drawable.ic_check), null, Modifier.size(16.dp), Good) }
                            Text(it, Modifier.weight(1f))
                        }
                    }
                }
            }
            if (type == "rule_intro") step.getJSONArray("rules").map { it }.forEach { RuleOverview(it, translate) }
            val mark = step.optJSONArray("highlight")?.strings().orEmpty()
            val cards: @Composable () -> Unit = {
                listOf("items", "examples").forEach { field ->
                    step.optJSONArray(field)?.map { it }?.forEach { SentenceCard(it, translate, audio, mark) }
                }
            }
            if (type == "grammar") {
                // Says which rule this is a piece of, so one part is never taken for the whole.
                topics.forEach { topic ->
                    val here = topic.parts.indices.filter { lesson.id in topic.parts[it].lessons }
                    if (here.isNotEmpty()) {
                        Panel(Modifier.testTag("rule_banner")) {
                            Text("قاعدة: ${topic.title}", fontWeight = FontWeight.Bold)
                            val which = here.joinToString(" و") { "${it + 1}" }
                            Text(
                                "هذا الدرس: ${if (here.size > 1) "الأجزاء" else "الجزء"} $which من ${topic.parts.size} · " +
                                    here.joinToString("، ") { topic.parts[it].title },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                GrammarRule(step, translate, cards)
            } else cards()
            step.optJSONArray("lines")?.map { it }?.let { lines ->
                lines.forEach {
                    val second = it.getString("speaker") != lines.first().getString("speaker")
                    DialogueBubble(it, translate, audio, second)
                }
            }
            if (type == "story") Story(step, translate, audio)
            if (type == "writing") TranslationTask(lesson.id, step) { written = it }
            questions.forEach { q ->
                Question(q, audio) { ok, given ->
                    course.answered(q, lesson.id, categoryOf(q, type), ok, given)
                    answered++
                    if (ok) correct++
                    if (type == "quiz" && answered == questions.size) {
                        val score = correct * 100 / questions.size
                        save(progress.copy(bestScore = maxOf(score, progress.bestScore ?: 0)))
                    }
                }
            }
            if (type == "quiz" && answered == questions.size) {
                val score = correct * 100 / questions.size
                val passed = score >= ExamRules.SKILL_MIN
                Panel(color = if (passed) GoodBg else BadBg) {
                    Text("نتيجتك: $score%", style = MaterialTheme.typography.titleLarge, color = if (passed) Good else Bad)
                    if (!passed) Text("تحتاج ${ExamRules.SKILL_MIN}% على الأقل. راجع الدرس وأعد المحاولة.")
                    TextButton(onClick = { answered = 0; correct = 0; attempt++ }) { Text("إعادة الاختبار") }
                }
            }
        }
    }
}
