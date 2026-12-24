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
import androidx.compose.material3.LinearProgressIndicator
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
fun HomeScreen(units: List<CourseUnit>, store: ProgressStore, openA1: () -> Unit) = Page {
    val context = LocalContext.current
    val passed = remember { examStore(context).getBoolean("passed", false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Navy, Violet)))
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Image(painterResource(R.drawable.ic_launcher_art), null, Modifier.size(84.dp).clip(RoundedCornerShape(20.dp)))
        Column {
            Text("Qavelyth", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("الإنجليزية الأمريكية خطوة بخطوة", color = Color(0xFFD9CFFF))
        }
    }
    Text("المستويات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

    val lessons = units.flatMap { it.lessons }
    val done = lessons.count { store.get(it.id).completed }
    Panel(Modifier.testTag("level_A1"), border = MaterialTheme.colorScheme.primary, onClick = openA1) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LabelBadge("A1", true)
            Column {
                Text("مبتدئ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "أكملت $done من ${lessons.size} من الدروس المتاحة",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        LinearProgressIndicator(
            progress = { if (lessons.isEmpty()) 0f else done.toFloat() / lessons.size },
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.secondary,
            trackColor = MaterialTheme.colorScheme.outlineVariant,
            drawStopIndicator = {},
        )
    }
    listOf("A2" to "أساسي", "B1" to "متوسط", "B2" to "فوق المتوسط").forEach { (level, name) ->
        val note = if (level == "A2" && passed) "نجحت في اختبار A1 · محتوى A2 قيد الإعداد" else "يُفتح بعد اختبار المستوى السابق"
        Entry("$level · $name", note, Modifier.testTag("level_$level"), null) { LockBadge() }
    }
}

@Composable
fun UnitsScreen(units: List<CourseUnit>, back: () -> Unit, exam: () -> Unit, open: (Int) -> Unit) = Page("وحدات A1", back) {
    units.forEach { unit ->
        val ready = unit.lessons.isNotEmpty()
        Entry(
            unit.title,
            if (ready) "${unit.lessons.size} دروس" else "قريباً",
            Modifier.testTag("unit_${unit.id}"),
            if (ready) ({ open(unit.id) }) else null,
        ) { LabelBadge("${unit.id}", ready) }
    }
    Entry("اختبار مستوى A1", "النجاح فيه يفتح المستوى التالي", Modifier.testTag("exam"), exam) { LabelBadge("✓", true) }
}

@Composable
fun LessonsScreen(unit: CourseUnit, store: ProgressStore, back: () -> Unit, open: (String) -> Unit) =
    Page(unit.title, back) {
        unit.lessons.forEachIndexed { i, lesson ->
            val p = store.get(lesson.id)
            val note = when {
                p.completed -> "مكتمل" + (p.bestScore?.let { " · أفضل نتيجة $it%" } ?: "")
                p.step > 0 -> "تابع من الخطوة ${p.step + 1}"
                else -> "${lesson.steps.size} خطوات"
            }
            Entry(lesson.title, note, Modifier.testTag("lesson_${lesson.id}"), { open(lesson.id) }) {
                if (p.completed) {
                    Badge(GoodBg) { Icon(painterResource(R.drawable.ic_check), "مكتمل", tint = Good) }
                } else {
                    LabelBadge("${i + 1}", true)
                }
            }
        }
    }
