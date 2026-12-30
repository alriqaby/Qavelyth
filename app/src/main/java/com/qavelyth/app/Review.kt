package com.qavelyth.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDirection
import org.json.JSONObject
import kotlin.random.Random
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

/** The answer to the card on screen: whether it counts, and what to tell the learner. */
private data class Outcome(val right: Boolean, val problems: List<String> = emptyList())

@Composable
fun ReviewScreen(units: List<CourseUnit>, course: Course, audio: AudioPlayer, back: () -> Unit) {
    val words = remember { learnedWords(units, course.completed()) }
    // Wrong meanings are drawn from the whole level, so there are always enough of them.
    val every = remember { learnedWords(units, units.flatMap { it.lessons }.map { it.id }.toSet()).values.toList() }
    var queue by remember { mutableStateOf(reviewQueue(words, course.cards(), today())) }
    var seen by remember { mutableStateOf(0) }
    val id = queue.firstOrNull()
    val word = id?.let { words[it] }

    if (id == null || word == null) {
        Page(title = "المراجعة اليومية", back = back) {
            Panel {
                Text(
                    if (seen > 0) "خلصت مراجعة هذه الجلسة 👍" else "لا توجد كلمات مستحقة الآن.",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        return
    }

    // A new turn starts with an empty answer, even when the same word comes round again.
    key(id, seen) {
        val card = remember { course.cards()[id] }
        val exercise = remember { exerciseFor(card) }
        var typed by remember { mutableStateOf("") }
        var outcome by remember { mutableStateOf<Outcome?>(null) }
        var nearly by remember { mutableStateOf(false) }
        val focus = LocalFocusManager.current
        val context = LocalContext.current
        val english = word.getString("en")
        val arabic = word.getString("ar")
        val example = word.getJSONObject("example")
        val colors = MaterialTheme.colorScheme

        fun finish(right: Boolean) {
            audio.release()
            val start = card ?: Card(today())
            course.grade(id, Scheduler.review(start, if (right) Grade.GOOD else Grade.AGAIN, today()))
            // A missed word comes round again before the session ends.
            queue = queue.drop(1) + if (right) emptyList() else listOf(id)
            seen++
            if (queue.isEmpty()) recordStudy(context)
        }

        fun check() {
            if (exercise == Exercise.SENTENCE) {
                outcome = when (val verdict = checkTranslation(typed, listOf(example.getString("en")))) {
                    is Verdict.Right -> Outcome(true, verdict.notes)
                    is Verdict.Close -> Outcome(false, verdict.problems)
                    Verdict.Different -> Outcome(false)
                }
            } else {
                // Two words with the same Arabic meaning both answer the question.
                val same = every.filter { it.getString("ar") == arabic }.map { it.getString("en") }
                val answer = checkWord(typed, listOf(english) + if (exercise == Exercise.WRITE) same else emptyList())
                if (answer == WordAnswer.NEARLY && !nearly) nearly = true
                else outcome = Outcome(answer == WordAnswer.RIGHT)
            }
            focus.clearFocus()
        }

        val result = outcome
        Page(
            title = "المراجعة اليومية",
            back = back,
            bottom = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.small)) {
                    when {
                        result != null -> {
                            if (!result.right && typed.isNotBlank() && exercise != Exercise.CHOOSE) {
                                TextButton({ finish(true) }, Modifier.fillMaxWidth().testTag("review_override")) {
                                    Text("جوابي صحيح أيضاً")
                                }
                            }
                            MainButton("التالي", Modifier.fillMaxWidth().testTag("review_next")) { finish(result.right) }
                        }
                        exercise != Exercise.CHOOSE -> {
                            MainButton(
                                "تحقق",
                                Modifier.fillMaxWidth().testTag("review_check"),
                                enabled = typed.isNotBlank(),
                                onClick = ::check,
                            )
                            TextButton(
                                {
                                    typed = ""
                                    outcome = Outcome(false)
                                    focus.clearFocus()
                                },
                                Modifier.fillMaxWidth().testTag("review_idk"),
                            ) { Text("ما أعرف") }
                        }
                    }
                }
            },
        ) {
            Text("باقي في الجلسة: ${queue.size}", color = colors.onSurfaceVariant)
            Text(
                when (exercise) {
                    Exercise.CHOOSE -> "اختر المعنى"
                    Exercise.WRITE -> "اكتب الكلمة بالإنجليزية"
                    Exercise.LISTEN -> "استمع واكتب الكلمة"
                    Exercise.SENTENCE -> "ترجم الجملة إلى الإنجليزية"
                },
                style = MaterialTheme.typography.titleMedium,
                color = colors.primary,
            )
            when (exercise) {
                Exercise.CHOOSE -> {
                    English {
                        Panel {
                            Text(english, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                            ListenButtons(word.getString("audio"), audio)
                        }
                    }
                    val options = remember {
                        val random = Random(id.hashCode() + seen)
                        val others = every.filter { it.getString("ar") != arabic }.shuffled(random)
                            .sortedBy { it.optString("pos") != word.optString("pos") }
                            .map { it.getString("ar") }.distinct().take(3)
                        (others + arabic).shuffled(random)
                    }
                    options.forEach { option ->
                        OutlinedButton(
                            onClick = { if (result == null) outcome = Outcome(option == arabic) },
                            modifier = Modifier.fillMaxWidth().height(Space.button),
                        ) {
                            val mark = if (result != null && option == arabic) " ✓" else ""
                            Text(option + mark, color = if (mark.isEmpty()) colors.onSurface else Good)
                        }
                    }
                }
                Exercise.WRITE -> Panel {
                    Text(arabic, style = MaterialTheme.typography.headlineMedium)
                    Text(word.optString("pos"), color = colors.onSurfaceVariant)
                }
                Exercise.LISTEN -> {
                    LaunchedEffect(Unit) { audio.play(word.getString("audio")) }
                    Panel {
                        ListenButtons(word.getString("audio"), audio)
                        if (english.lowercase() in SOUND_ALIKES) Text("معناها: $arabic")
                    }
                }
                Exercise.SENTENCE -> Panel {
                    Text(example.getString("ar"), style = MaterialTheme.typography.titleLarge)
                }
            }
            if (exercise != Exercise.CHOOSE) {
                English {
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        modifier = Modifier.fillMaxWidth().testTag("review_input"),
                        enabled = result == null,
                        keyboardOptions = KeyboardOptions(
                            capitalization = if (exercise == Exercise.SENTENCE) KeyboardCapitalization.Sentences
                            else KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                        ),
                        textStyle = MaterialTheme.typography.titleLarge.copy(textDirection = TextDirection.Ltr),
                    )
                }
                if (nearly && result == null) Text("قريب! راجع حرفاً واحداً وحاول مرة ثانية.", color = Bad)
            }
            if (result != null) {
                Panel(color = if (result.right) GoodBg else BadBg) {
                    Text(if (result.right) "صحيح ✓" else "الجواب:", color = if (result.right) Good else Bad)
                    result.problems.forEach { Text(it, color = if (result.right) Good else Bad) }
                }
                English {
                    Panel {
                        Text(english, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Translation(arabic, MaterialTheme.typography.titleMedium)
                        ListenButtons(word.getString("audio"), audio)
                        Text(example.getString("en"), style = MaterialTheme.typography.titleMedium)
                        Translation(example.getString("ar"))
                        ListenButtons(example.getString("audio"), audio)
                    }
                }
            }
        }
    }
}
