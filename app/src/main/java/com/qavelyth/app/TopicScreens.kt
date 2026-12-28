package com.qavelyth.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

fun statusText(topic: Topic, status: TopicStatus, completed: Set<String>): String {
    val learned = topic.parts.count { Topics.learned(it, completed) }
    return when (status) {
        TopicStatus.NEW -> "لم تبدأ"
        TopicStatus.LEARNING -> "تتعلمها · $learned من ${topic.parts.size}"
        TopicStatus.READY -> "جاهزة للاختبار"
        TopicStatus.COMPLETE -> "مكتملة"
        TopicStatus.MASTERED -> "متقنة"
    }
}

private fun Course.statusOf(topic: Topic, completed: Set<String>, scores: Map<String, Int>, wrong: Set<String>) =
    Topics.status(topic, completed, topic.parts.indices.map { scores[topic.key(it)] }, topic.source in wrong)

@Composable
fun TopicsScreen(topics: List<Topic>, course: Course, back: () -> Unit, open: (String) -> Unit) =
    Page("مراجعة القواعد", back) {
        val completed = remember { course.completed() }
        val scores = remember { course.partScores() }
        val wrong = remember { course.mistakes().map { it.source }.toSet() }
        // The lessons teach; this page is for going over what they taught.
        val studied = topics.filter { topic -> topic.parts.any { Topics.learned(it, completed) } }
        Text(
            if (studied.isEmpty()) "تظهر القواعد هنا بعد ما تدرسها في الدروس."
            else "القواعد التي أخذتها في دروسك. راجعها واختبر نفسك.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        studied.forEach { topic ->
            val status = course.statusOf(topic, completed, scores, wrong)
            Panel(Modifier.testTag("topic_${topic.id}"), onClick = { open(topic.id) }) {
                Text(topic.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    statusText(topic, status, completed),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status >= TopicStatus.COMPLETE) Good else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Meter(topic.parts.count { Topics.learned(it, completed) }, topic.parts.size)
            }
        }
    }

/** The map of one rule: what it is for, its parts, where the learner stands, and the assessment. */
@Composable
fun TopicScreen(
    topic: Topic,
    topics: List<Topic>,
    units: List<CourseUnit>,
    course: Course,
    back: () -> Unit,
    openLesson: (Int, String) -> Unit,
    assess: () -> Unit,
) {
    val completed = remember { course.completed() }
    val scores = remember { course.partScores() }
    val wrong = remember { course.mistakes().map { it.source }.toSet() }
    val status = course.statusOf(topic, completed, scores, wrong)
    val taught = topic.parts.all { Topics.learned(it, completed) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Page(
        title = topic.title,
        back = back,
        bottom = {
            MainButton(
                when {
                    !taught -> "الاختبار يُفتح بعد تعلم كل الأجزاء"
                    status == TopicStatus.READY -> "اختبر القاعدة"
                    else -> "أعد الاختبار"
                },
                Modifier.fillMaxWidth().testTag("assess"),
                enabled = taught,
                onClick = assess,
            )
        },
    ) {
        Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(topic.goal, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(
                "المستوى A1 · ${statusText(topic, status, completed)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        if (topic.needs.isNotEmpty()) {
            val names = topic.needs.map { id -> topics.first { it.id == id }.title }
            Text("قبلها: ${names.joinToString("، ")}", color = muted)
        }

        SectionTitle("ما أخذته من القاعدة")
        val lessons = units.flatMap { unit -> unit.lessons.map { it.id to (unit to it) } }.toMap()
        topic.parts.forEachIndexed { i, part ->
            if (!Topics.learned(part, completed)) return@forEachIndexed
            val score = scores[topic.key(i)]
            Panel {
                Text("${i + 1}. ${part.title}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (score != null) {
                    Text(
                        "نتيجة الاختبار $score%",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (score >= Topics.PASS) Good else Bad,
                    )
                }
                part.lessons.forEach { id ->
                    val (unit, lesson) = lessons.getValue(id)
                    lesson.steps.filter { it.getString("type") == "grammar" }.forEach { step ->
                        step.getJSONArray("explain").map { it }.forEach {
                            Text(it.getString("title"), fontWeight = FontWeight.Bold)
                            Text(it.getString("text"), color = muted)
                        }
                        English {
                            step.getJSONArray("rules").map { it }.forEach {
                                Text(it.getString("example"), Modifier.fillMaxWidth())
                                Translation(it.getString("ar"))
                            }
                        }
                    }
                    OutlinedButton({ openLesson(unit.id, id) }, Modifier.testTag("open_$id")) {
                        Text("الدرس: ${lesson.title}")
                    }
                }
            }
        }
        val left = topic.parts.count { !Topics.learned(it, completed) }
        if (left > 0) Text("باقي ${left} من ${topic.parts.size} أجزاء تأتي في دروسك القادمة.", color = muted)

        if (topic.canDo.isNotEmpty()) {
            SectionTitle("بعد إتقانها تقدر")
            Panel { topic.canDo.forEach { Text("• $it") } }
        }

        val mistakes = topic.parts.flatMap { it.lessons }.distinct()
            .filter { it in completed }
            .flatMap { lessons.getValue(it).second.steps }
            .filter { it.getString("type") == "grammar" }
            .flatMap { step -> step.getJSONArray("mistakes").map { it } }
        if (mistakes.isNotEmpty()) {
            SectionTitle("أخطاء شائعة")
            mistakes.forEach {
                Panel {
                    English {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("✗", color = Bad)
                            Text(it.getString("wrong"), color = Bad)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("✓", color = Good)
                            Text(it.getString("right"), color = Good)
                        }
                    }
                    Text(it.getString("note"), color = muted)
                }
            }
        }
    }
}

/** The assessment of a whole rule, part by part, so a weak part shows by name. */
@Composable
fun TopicTestScreen(
    topic: Topic,
    course: Course,
    audio: AudioPlayer,
    back: () -> Unit,
) {
    var round by rememberSaveable { mutableStateOf(0) }
    val parts = rememberSaveable(round) {
        val scores = course.partScores()
        ArrayList(Topics.toAssess(topic.parts.indices.map { scores[topic.key(it)] }))
    }
    val queue = parts.flatMap { part -> topic.parts[part].questions.map { part to it } }
    var index by rememberSaveable(round) { mutableStateOf(0) }
    var answered by rememberSaveable(round) { mutableStateOf(false) }
    var right by rememberSaveable(round) { mutableStateOf(0) }
    val current = queue.getOrNull(index)

    if (current != null) {
        val (part, question) = current
        key(round, index) {
            Page(
                title = "اختبار: ${topic.title}",
                back = back,
                below = { Meter(index, queue.size) },
                bottom = {
                    MainButton(
                        if (index < queue.lastIndex) "التالي" else "النتيجة",
                        Modifier.fillMaxWidth().testTag("test_next"),
                        enabled = answered,
                    ) {
                        audio.release()
                        answered = false
                        if (queue.getOrNull(index + 1)?.first != part) right = 0
                        index++
                    }
                },
            ) {
                Text(topic.parts[part].title, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Question(question, audio) { ok, given ->
                    course.answered(question, topic.source, categoryOf(question, "grammar"), ok, given)
                    if (ok) right++
                    answered = true
                    if (queue.getOrNull(index + 1)?.first != part) {
                        course.savePartScore(topic.key(part), right * 100 / topic.parts[part].questions.size)
                    }
                }
            }
        }
        return
    }

    val scores = remember(round) { course.partScores() }
    val weak = topic.parts.indices.filter { (scores[topic.key(it)] ?: 0) < Topics.PASS }
    Page(
        title = "نتيجة الاختبار",
        back = back,
        bottom = { MainButton("رجوع إلى القاعدة", Modifier.fillMaxWidth().testTag("test_done"), onClick = back) },
    ) {
        Panel(color = if (weak.isEmpty()) GoodBg else BadBg) {
            Text(
                if (weak.isEmpty()) "أكملت القاعدة" else "بقي ${weak.size} من ${topic.parts.size} أجزاء تحتاج تدريباً",
                style = MaterialTheme.typography.titleLarge,
                color = if (weak.isEmpty()) Good else Bad,
            )
            Text("الجزء ينجح بنتيجة ${Topics.PASS}% أو أكثر، والإتقان 100% في كل الأجزاء.")
        }
        topic.parts.forEachIndexed { i, part ->
            Panel {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(part.title, Modifier.weight(1f))
                    val score = scores[topic.key(i)] ?: 0
                    Text("$score%", color = if (score >= Topics.PASS) Good else Bad, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (weak.isNotEmpty()) {
            Text(
                "راجع دروس الأجزاء الضعيفة من صفحة القاعدة. أسئلتك الخاطئة محفوظة في «أخطائي».",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (topic.parts.indices.any { scores[topic.key(it)] != 100 }) {
            OutlinedButton({ round++ }, Modifier.fillMaxWidth().testTag("test_again")) { Text("أعد ما أخطأت فيه") }
        }
    }
}
