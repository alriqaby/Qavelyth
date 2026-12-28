package com.qavelyth.app

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight

/** The notebook: every open mistake, and a run through them one question at a time. */
@Composable
fun MistakesScreen(units: List<CourseUnit>, topics: List<Topic>, course: Course, audio: AudioPlayer, back: () -> Unit) {
    var round by remember { mutableStateOf(0) }
    var queue by remember { mutableStateOf(emptyList<Mistake>()) }
    var index by remember { mutableStateOf(0) }
    var answered by remember { mutableStateOf(false) }
    val current = queue.getOrNull(index)

    if (current != null) {
        key(round, index) {
            Page(
                title = "مراجعة الأخطاء",
                back = { audio.release(); queue = emptyList() },
                below = { Meter(index, queue.size) },
                bottom = {
                    MainButton(
                        if (index < queue.lastIndex) "التالي" else "إنهاء المراجعة",
                        Modifier.testTag("mistake_next"),
                        enabled = answered,
                    ) {
                        audio.release()
                        answered = false
                        index++
                    }
                },
            ) {
                Question(current.question, audio) { ok, given ->
                    course.answered(current.question, current.source, current.category, ok, given)
                    answered = true
                }
            }
        }
        return
    }

    val open = remember(round, index) { course.mistakes() }
    val names = remember {
        units.flatMap { it.lessons }.associate { it.id to it.title } +
            topics.associate { it.source to "اختبار القاعدة: ${it.title}" }
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Page(
        title = "أخطائي",
        back = back,
        bottom = if (open.isEmpty()) null else {
            {
                MainButton("راجع أخطائي (${open.size})", Modifier.testTag("mistakes_start")) {
                    index = 0
                    answered = false
                    round++
                    queue = open
                }
            }
        },
    ) {
        if (open.isEmpty()) {
            Panel { Text("لا توجد أخطاء تحتاج مراجعة. أي سؤال تخطئ فيه يظهر هنا.") }
        }
        open.forEach { mistake ->
            val q = mistake.question
            Panel {
                Text(q.getString("prompt"), fontWeight = FontWeight.Bold)
                listOf(q.optString("show"), q.optString("en")).firstOrNull { it.isNotEmpty() }?.let {
                    English { Text(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge) }
                }
                if (mistake.given.isNotEmpty()) Text("إجابتك: ${mistake.given}", color = Bad)
                Text("الصحيح: ${correctAnswer(q)}", color = Good)
                q.optString("why").takeIf { it.isNotEmpty() }?.let { Text(it, color = muted) }
                Text(
                    "${mistake.category} · ${names[mistake.source] ?: "اختبار المستوى"} · أخطأت ${mistake.times} مرة",
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                )
            }
        }
    }
}
