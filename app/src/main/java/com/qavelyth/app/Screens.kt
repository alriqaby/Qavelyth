package com.qavelyth.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun Page(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
private fun Item(title: String, note: String, tag: String, onClick: (() -> Unit)?) {
    val body: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        }
    }
    val modifier = Modifier.fillMaxWidth().testTag(tag)
    if (onClick == null) Card(modifier, content = body) else Card(onClick, modifier, content = body)
}

@Composable
fun HomeScreen(openA1: () -> Unit) = Page("Qavelyth") {
    Item("A1 — مبتدئ", "مفتوح", "level_A1", openA1)
    listOf("A2" to "أساسي", "B1" to "متوسط", "B2" to "فوق المتوسط").forEach { (level, name) ->
        Item("$level — $name", "🔒 يُفتح بعد النجاح في الاختبار الشامل للمستوى السابق", "level_$level", null)
    }
}

@Composable
fun UnitsScreen(units: List<CourseUnit>, open: (Int) -> Unit) = Page("وحدات A1") {
    units.forEach { unit ->
        val ready = unit.lessons.isNotEmpty()
        Item(
            "${unit.id}. ${unit.title}",
            if (ready) "درس تجريبي واحد متاح" else "قريباً",
            "unit_${unit.id}",
            if (ready) ({ open(unit.id) }) else null,
        )
    }
}

@Composable
fun LessonsScreen(unit: CourseUnit, store: ProgressStore, open: (String) -> Unit) = Page(unit.title) {
    unit.lessons.forEach { lesson ->
        val p = store.get(lesson.id)
        val note = when {
            p.completed -> "✓ مكتمل" + (p.bestScore?.let { " — أفضل نتيجة $it%" } ?: "")
            p.step > 0 -> "تابع من الخطوة ${p.step + 1}"
            else -> "لم يبدأ"
        }
        Item(lesson.title, note, "lesson_${lesson.id}") { open(lesson.id) }
    }
}
