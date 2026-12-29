package com.qavelyth.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
private fun Entry(
    title: String,
    note: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)?,
    badge: @Composable () -> Unit,
) {
    Panel(modifier.alpha(if (onClick == null) 0.6f else 1f), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            badge()
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LabelBadge(label: String, active: Boolean) {
    val colors = MaterialTheme.colorScheme
    Badge(if (active) colors.primary else colors.primaryContainer) {
        Text(label, color = if (active) colors.onPrimary else colors.onPrimaryContainer, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LockBadge() = Badge(MaterialTheme.colorScheme.outlineVariant) {
    Icon(painterResource(R.drawable.ic_lock), "مقفل", Modifier.size(20.dp), MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun HomeScreen(
    units: List<CourseUnit>,
    course: Course,
    resume: (Int, String) -> Unit,
    settings: () -> Unit,
    mistakes: () -> Unit,
    review: () -> Unit,
    grammar: () -> Unit,
    speaking: () -> Unit,
    listening: () -> Unit,
    topics: List<Topic>,
    openA1: () -> Unit,
) = Page {
    val context = LocalContext.current
    val passed = remember { examStore(context).getBoolean("passed", false) }
    val progress = remember { course.all() }
    val completed = progress.filterValues { it.completed }.keys
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Space.corner))
            .background(Brush.linearGradient(listOf(Navy, Violet)))
            .padding(Space.screen),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.gap),
    ) {
        Image(painterResource(R.drawable.ic_launcher_art), null, Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)))
        Column(Modifier.weight(1f)) {
            Text("Qavelyth", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("الإنجليزية الأمريكية خطوة بخطوة", color = Color(0xFFD9CFFF), style = MaterialTheme.typography.bodySmall)
        }
        IconButton(settings, Modifier.testTag("settings")) {
            Icon(painterResource(R.drawable.ic_settings), "الإعدادات", tint = Color.White)
        }
    }

    val next = Progression.current(course.order, completed)
    units.firstOrNull { unit -> unit.lessons.any { it.id == next } }?.let { unit ->
        val lesson = unit.lessons.first { it.id == next }
        val step = progress[lesson.id]?.step ?: 0
        val inUnit = unit.lessons.count { it.id in completed }
        val on = MaterialTheme.colorScheme.onPrimaryContainer
        Panel(
            Modifier.testTag("continue"),
            color = MaterialTheme.colorScheme.primaryContainer,
            onClick = { resume(unit.id, lesson.id) },
        ) {
            Text(
                if (completed.isEmpty() && step == 0) "ابدأ التعلم" else "تابع التعلم",
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = on,
            )
            Text(lesson.title, style = MaterialTheme.typography.titleMedium, color = on)
            if (step > 0) Text("الخطوة ${step + 1} من ${lesson.steps.size}", style = MaterialTheme.typography.bodySmall, color = on)
            Text("الوحدة ${unit.id}: ${unit.title} · $inUnit من ${unit.lessons.size} دروس", color = on)
            Meter(inUnit, unit.lessons.size)
        }
    }

    val words = remember { learnedWords(units, completed) }
    val queue = remember { reviewQueue(words, course.cards(), today()) }
    Panel(Modifier.testTag("review"), onClick = if (queue.isEmpty()) null else review) {
        Text("المراجعة اليومية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            when {
                words.isEmpty() -> "تظهر كلماتك هنا بعد إكمال أول درس"
                queue.isEmpty() -> "لا توجد كلمات مستحقة اليوم"
                else -> "كلمات تنتظرك: ${queue.size}"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val wrong = remember { course.mistakes().size }
    Panel(Modifier.testTag("mistakes"), onClick = mistakes) {
        Text("أخطائي", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            if (wrong == 0) "لا توجد أخطاء للمراجعة" else "أسئلة تحتاج مراجعة: $wrong",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    val rules = remember {
        val scores = course.partScores()
        topics.count { topic ->
            val best = topic.parts.indices.map { scores[topic.key(it)] }
            Topics.status(topic, completed, best, false) >= TopicStatus.COMPLETE
        }
    }
    Panel(Modifier.testTag("grammar"), onClick = grammar) {
        Text("مراجعة القواعد", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            "ذاكر ما أخذته واختبر نفسك · أكملت $rules من ${topics.size}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Panel(Modifier.testTag("speaking"), onClick = if (completed.isEmpty()) null else speaking) {
        Text("تدريب التحدث", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            if (completed.isEmpty()) "يبدأ بعد إكمال أول درس" else "استمع، سجّل، وقارن بصوتك",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Panel(Modifier.testTag("listening"), onClick = listening) {
        Text("تدريب الاستماع", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            "محادثة أطول لكل وحدة مع أسئلة فهم",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    SectionTitle("المستويات")
    val total = course.order.size
    val done = course.order.count { it in completed }
    val status = when {
        passed -> "نجحت في اختبار المستوى"
        done == total -> "اختبار المستوى مفتوح"
        else -> "باقي على اختبار المستوى: ${total - done}"
    }
    Panel(Modifier.testTag("level_A1"), border = MaterialTheme.colorScheme.primary, onClick = openA1) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LabelBadge("A1", true)
            Column {
                Text("مبتدئ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "أكملت $done من $total درساً · $status",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Meter(done, total)
    }
    listOf("A2" to "أساسي", "B1" to "متوسط", "B2" to "فوق المتوسط").forEach { (level, name) ->
        val note = if (level == "A2" && passed) "نجحت في اختبار A1 · محتوى A2 قيد الإعداد" else "يُفتح بعد اختبار المستوى السابق"
        Entry("$level · $name", note, Modifier.testTag("level_$level"), null) { LockBadge() }
    }
}

@Composable
fun UnitsScreen(units: List<CourseUnit>, course: Course, back: () -> Unit, exam: () -> Unit, open: (Int) -> Unit) =
    Page("وحدات A1", back) {
        val completed = remember { course.completed() }
        val current = Progression.current(course.order, completed)
        units.forEach { unit ->
            val done = unit.lessons.count { it.id in completed }
            val ready = unit.lessons.any { it.id in completed || it.id == current }
            val title = unit.title
            val modifier = Modifier.testTag("unit_${unit.id}")
            if (ready) {
                Entry(title, "أكملت $done من ${unit.lessons.size}", modifier, { open(unit.id) }) {
                    if (done == unit.lessons.size) DoneBadge() else LabelBadge("${unit.id}", true)
                }
            } else {
                Entry(title, "أكمل الوحدة السابقة أولاً", modifier, null) { LockBadge() }
            }
        }
        val total = course.order.size
        if (Progression.allDone(course.order, completed)) {
            Entry("اختبار مستوى A1", "أكملت كل الدروس، تقدر تختبر الآن", Modifier.testTag("exam"), exam) {
                LabelBadge("✓", true)
            }
        } else {
            val note = "يُفتح بعد إكمال كل الدروس (${completed.count { it in course.order }} من $total)"
            Entry("اختبار مستوى A1", note, Modifier.testTag("exam"), null) { LockBadge() }
        }
    }

@Composable
private fun DoneBadge() = Badge(GoodBg) { Icon(painterResource(R.drawable.ic_check), "مكتمل", tint = Good) }

@Composable
fun LessonsScreen(unit: CourseUnit, course: Course, back: () -> Unit, open: (String) -> Unit) =
    Page(unit.title, back) {
        val progress = remember { course.all() }
        val completed = progress.filterValues { it.completed }.keys
        unit.lessons.forEachIndexed { i, lesson ->
            val p = progress[lesson.id] ?: Progress()
            val modifier = Modifier.testTag("lesson_${lesson.id}")
            if (Progression.isOpen(course.order, completed, lesson.id)) {
                val note = when {
                    p.completed -> "مكتمل" + (p.bestScore?.let { " · أفضل نتيجة $it%" } ?: "")
                    p.step > 0 -> "تابع من الخطوة ${p.step + 1}"
                    else -> "${lesson.steps.size} خطوات"
                }
                Entry(lesson.title, note, modifier, { open(lesson.id) }) {
                    if (p.completed) DoneBadge() else LabelBadge("${i + 1}", true)
                }
            } else {
                Entry(lesson.title, "أكمل الدرس السابق أولاً", modifier, null) { LockBadge() }
            }
        }
    }
