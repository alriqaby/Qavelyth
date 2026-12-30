package com.qavelyth.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate

private val Flame = Color(0xFFF97316)
private val dayLetters = listOf("ن", "ث", "ر", "خ", "ج", "س", "ح") // Monday first, as DayOfWeek counts

@Composable
fun StreakCard() {
    val context = LocalContext.current
    val streak = remember { loadStreak(context) }
    val today = today()
    val count = streak.current(today)
    val done = streak.doneToday(today)
    val colors = MaterialTheme.colorScheme
    Panel(Modifier.testTag("streak")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.gap)) {
            // Grey until today's work is done.
            Text("🔥", Modifier.alpha(if (done) 1f else 0.3f), style = MaterialTheme.typography.displaySmall)
            Column(Modifier.weight(1f)) {
                Text(
                    if (count == 0) "الشعلة" else "شعلتك: ${dayCount(count)}",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                )
                Text(
                    when {
                        done -> "أحسنت، شعلة اليوم مشتعلة ✓"
                        count > 0 -> "أكمل درساً أو مراجعة اليوم حتى لا تنطفئ"
                        else -> "أكمل درساً أو مراجعة لتشعل شعلتك"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                if (streak.best > 1) {
                    Text("أطول سلسلة: ${dayCount(streak.best)}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            (today - 6..today).forEach { day ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val lit = day in streak.days
                    Box(
                        Modifier.size(28.dp).background(if (lit) Flame else colors.outlineVariant, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { if (lit) Text("✓", color = Color.White, fontWeight = FontWeight.Bold) }
                    Text(
                        dayLetters[LocalDate.ofEpochDay(day).dayOfWeek.ordinal],
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal,
                        color = if (day == today) colors.primary else colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
