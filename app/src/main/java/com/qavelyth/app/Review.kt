package com.qavelyth.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import org.json.JSONObject
import java.time.LocalDate

private const val DUE_PER_SESSION = 30
private const val NEW_PER_SESSION = 10

fun today(): Long = LocalDate.now().toEpochDay()

/** Vocabulary of the finished lessons, keyed by the word's recording. */
fun learnedWords(units: List<CourseUnit>, completed: Set<String>): Map<String, JSONObject> =
    units.flatMap { it.lessons }.filter { it.id in completed }
        .flatMap { lesson -> lesson.steps.filter { it.getString("type") == "vocab" } }
        .flatMap { step -> step.getJSONArray("items").map { it } }
        .associateBy { it.getString("audio") }

/** Today's session: words that are due, oldest first, then a few never reviewed. */
fun reviewQueue(words: Map<String, JSONObject>, cards: Map<String, Card>, today: Long): List<String> {
    val due = words.keys.filter { id -> cards[id]?.let { it.due <= today } == true }
        .sortedBy { cards.getValue(it).due }.take(DUE_PER_SESSION)
    return due + words.keys.filter { it !in cards }.take(NEW_PER_SESSION)
}

@Composable
fun ReviewScreen(units: List<CourseUnit>, course: Course, audio: AudioPlayer, back: () -> Unit) {
    val words = remember { learnedWords(units, course.completed()) }
    var queue by remember { mutableStateOf(reviewQueue(words, course.cards(), today())) }
    var shown by remember { mutableStateOf(false) }
    var seen by remember { mutableStateOf(0) }
    val id = queue.firstOrNull()
    val word = id?.let { words[it] }

    Page(
        title = "المراجعة اليومية",
        back = back,
        bottom = if (word == null) null else {
            {
                if (!shown) {
                    MainButton("أظهر المعنى", Modifier.fillMaxWidth().testTag("review_show")) { shown = true }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.small)) {
                        val card = course.cards()[id] ?: Card(today())
                        Grade.entries.forEach { grade ->
                            val days = Scheduler.review(card, grade, today()).interval
                            OutlinedButton(
                                onClick = {
                                    audio.release()
                                    course.grade(id, Scheduler.review(card, grade, today()))
                                    // A forgotten word comes round again before the session ends.
                                    queue = queue.drop(1) + if (grade == Grade.AGAIN) listOf(id) else emptyList()
                                    shown = false
                                    seen++
                                },
                                Modifier.weight(1f).height(Space.button).testTag("grade_${grade.name}"),
                                contentPadding = PaddingValues(),
                            ) {
                                Text(
                                    grade.label + "\n" + if (days == 0) "الآن" else "$days يوم",
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }
        },
    ) {
        if (word == null) {
            Panel {
                Text(
                    if (seen > 0) "خلصت مراجعة هذه الجلسة 👍" else "لا توجد كلمات مستحقة الآن.",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        } else {
            Text("باقي في الجلسة: ${queue.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            English {
                Panel {
                    Text(word.getString("en"), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    ListenButtons(word.getString("audio"), audio)
                    if (shown) {
                        Translation(word.getString("ar"), MaterialTheme.typography.headlineSmall)
                        word.optJSONObject("example")?.let {
                            Text(it.getString("en"), style = MaterialTheme.typography.titleMedium)
                            Translation(it.getString("ar"))
                            ListenButtons(it.getString("audio"), audio)
                        }
                    }
                }
            }
        }
    }
}
