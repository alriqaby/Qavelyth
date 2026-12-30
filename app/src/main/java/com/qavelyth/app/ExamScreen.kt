package com.qavelyth.app

import android.content.Context
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import kotlin.random.Random

fun examStore(context: Context) = context.getSharedPreferences("exam", Context.MODE_PRIVATE)

data class ExamItem(val skill: Skill, val unit: Int, val question: JSONObject, val passage: List<String> = emptyList())

private val skillNames = mapOf(
    Skill.VOCABULARY to "المفردات", Skill.GRAMMAR to "القواعد", Skill.READING to "القراءة",
    Skill.LISTENING to "الاستماع", Skill.COMMUNICATION to "التواصل اليومي", Skill.CONTROLLED_WRITING to "ترتيب الجمل",
)

/** Forms whose questions never overlap; attempts take them in turn. */
const val EXAM_FORMS = 3

fun formOf(seed: Long): Int = seed.mod(EXAM_FORMS)

/** A new seed for the form after [previous]'s. The seed holds both the form and the draw inside it. */
fun nextSeed(previous: Long, now: Long): Long =
    now / EXAM_FORMS * EXAM_FORMS + if (previous == 0L) 0 else (formOf(previous) + 1) % EXAM_FORMS

/** One exam. The same seed always gives the same questions, so an attempt can be resumed. */
fun examForm(bank: JSONObject, seed: Long): List<ExamItem> {
    val random = Random(seed)
    val form = formOf(seed)
    fun perUnit(key: String, skill: Skill) = bank.getJSONArray(key).map { it }
        .groupBy { it.getInt("unit") }.toSortedMap()
        .mapNotNull { (unit, questions) ->
            // Each question of a unit belongs to one form only.
            val mine = questions.filterIndexed { i, _ -> (i + unit) % EXAM_FORMS == form }
            if (mine.isEmpty()) null else ExamItem(skill, unit, mine.random(random))
        }

    val reading = bank.getJSONArray("reading").map { it }
        .filterIndexed { i, _ -> i % EXAM_FORMS == form }.shuffled(random).take(2).flatMap { story ->
        val passage = story.getJSONArray("passage").strings()
        story.getJSONArray("questions").map { ExamItem(Skill.READING, story.getInt("unit"), it, passage) }
    }
    return perUnit("vocabulary", Skill.VOCABULARY) +
        perUnit("grammar", Skill.GRAMMAR) +
        reading +
        perUnit("listening", Skill.LISTENING) +
        perUnit("communication", Skill.COMMUNICATION) +
        perUnit("writing", Skill.CONTROLLED_WRITING).shuffled(random).take(6)
}

@Composable
fun ExamScreen(level: Level, audio: AudioPlayer, back: () -> Unit) {
    val context = LocalContext.current
    val store = remember { examStore(context) }
    // Answers are matched to questions by position, so an attempt from an older question bank is dropped.
    val bank = remember { level.exam.toString().hashCode() }
    var seed by remember { mutableStateOf(if (store.getInt("bank", 0) == bank) store.getLong("seed", 0L) else 0L) }
    var answers by remember { mutableStateOf(store.getString("answers", "").orEmpty()) }
    var finished by remember { mutableStateOf(store.getBoolean("finished", false)) }
    val items = remember(seed) { if (seed == 0L) emptyList() else examForm(level.exam, seed) }

    fun start() {
        seed = nextSeed(store.getLong("seed", 0L), System.currentTimeMillis())
        answers = ""
        finished = false
        store.edit().putInt("bank", bank).putLong("seed", seed).putString("answers", "").putBoolean("finished", false).apply()
        val writing = context.getSharedPreferences("writing", Context.MODE_PRIVATE)
        writing.edit().apply { writing.all.keys.filter { it.startsWith("a1_exam") }.forEach(::remove) }.apply()
    }

    when {
        seed == 0L -> Intro(level, back) { start() }
        answers.length < items.size -> {
            val index = answers.length
            var answer by rememberSaveable(seed, index) { mutableStateOf<Boolean?>(null) }
            key(seed, index) {
                val item = items[index]
                Page(
                    title = skillNames.getValue(item.skill),
                    back = back,
                    below = {
                        LinearProgressIndicator(
                            progress = { index.toFloat() / items.size },
                            modifier = Modifier.fillMaxWidth(),
                            drawStopIndicator = {},
                        )
                    },
                    bottom = {
                        Button(
                            onClick = {
                                audio.release()
                                answers += if (answer == true) "1" else "0"
                                store.edit().putString("answers", answers).apply()
                            },
                            Modifier.fillMaxWidth().height(52.dp).testTag("exam_next"),
                            enabled = answer != null,
                        ) { Text("التالي") }
                    },
                ) {
                    Text("النموذج ${formOf(seed) + 1} من $EXAM_FORMS", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "السؤال ${index + 1} من ${items.size}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (item.passage.isNotEmpty()) {
                        English { Panel { Text(item.passage.joinToString(" "), style = MaterialTheme.typography.titleMedium) } }
                    }
                    Question(item.question, audio, exam = true) { ok, _ -> answer = ok }
                }
            }
        }
        !finished -> Production(level, formOf(seed), audio, back) {
            finished = true
            store.edit().putBoolean("finished", true).apply()
        }
        else -> Results(level, items, answers, back) { start() }
    }
}

@Composable
private fun Intro(level: Level, back: () -> Unit, start: () -> Unit) = Page(
    title = "اختبار مستوى A1",
    back = back,
    bottom = { Button(start, Modifier.fillMaxWidth().height(52.dp).testTag("exam_start")) { Text("ابدأ الاختبار") } },
) {
    Panel {
        Text("يشمل كل وحدات A1: المفردات، والقواعد، والقراءة، والاستماع، والتواصل، وترتيب الجمل.")
        Text("النجاح: ${ExamRules.OVERALL_MIN}% في المجموع، و${ExamRules.SKILL_MIN}% على الأقل في كل مهارة.")
        Text("بعدها ترجمة يصححها التطبيق، وتحدث تقيّمه بنفسك. لا يدخلان في الدرجة.")
        Text("للاختبار ثلاثة نماذج تتبدل مع كل محاولة، ولا يتكرر سؤال بينها.")
        Text("إجابتك محفوظة، وتقدر تخرج وتكمل لاحقاً. ولا تخسر أي تقدم إذا لم تنجح.")
    }
}

/** Translation and speaking. Both are required and neither is scored; speaking is self-assessed. */
@Composable
private fun Production(level: Level, form: Int, audio: AudioPlayer, back: () -> Unit, done: () -> Unit) {
    var translated by remember { mutableStateOf(false) }
    var spoke by rememberSaveable { mutableStateOf(false) }
    var missing by rememberSaveable { mutableStateOf(false) }
    Page(
        title = "الترجمة والتحدث",
        back = back,
        bottom = {
            Button(
                onClick = {
                    if (spoke && translated) done() else missing = true
                },
                Modifier.fillMaxWidth().height(52.dp),
            ) { Text("اعرض النتيجة") }
        },
    ) {
        if (missing) Text("ترجم كل سطر (أو أظهر نموذجه) وأكمل مهمة التحدث أولاً.", color = Bad)
        // Each form has its own translation text.
        val task = remember {
            val all = level.exam.getJSONObject("writingTask")
            JSONObject(all.toString()).put("texts", org.json.JSONArray().put(all.getJSONArray("texts").getJSONObject(form)))
        }
        TranslationTask("a1_exam", task) { translated = it }
        Heading("التحدث")
        Text("استمع لكل جملة ثم قلها بصوت عالٍ وقارن.")
        level.exam.getJSONArray("speaking").map { it }.forEach { SentenceCard(it, false, audio) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(spoke, { spoke = it })
            Text("قلت الجمل بصوت عالٍ وقارنتها")
        }
    }
}

@Composable
private fun Results(level: Level, items: List<ExamItem>, answers: String, back: () -> Unit, again: () -> Unit) {
    val context = LocalContext.current
    val scores = Skill.entries.associateWith { skill ->
        val mine = items.indices.filter { items[it].skill == skill }
        if (mine.isEmpty()) 0 else mine.count { answers[it] == '1' } * 100 / mine.size
    }
    val result = ExamRules.evaluate(scores)
    LaunchedEffect(answers) {
        val prefs = examStore(context)
        val mark = "${prefs.getLong("seed", 0)}"
        if (prefs.getString("noted", "") != mark) {
            val store = ProgressStore(context)
            items.indices.filter { answers[it] == '0' }.forEach {
                val item = items[it]
                store.answered(item.question, "exam", skillNames.getValue(item.skill), false, "")
            }
            store.close()
            prefs.edit().putString("noted", mark).apply()
        }
    }
    // A pass is remembered for good; a later failed attempt never takes it away.
    if (result.passed) examStore(context).edit().putBoolean("passed", true).apply()
    val weakUnits = items.indices.filter { answers[it] == '0' }.map { items[it].unit }
        .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(3)

    Page(
        title = "النتيجة",
        back = back,
        bottom = { Button(again, Modifier.fillMaxWidth().height(52.dp)) { Text("محاولة جديدة بأسئلة مختلفة") } },
    ) {
        Panel(color = if (result.passed) GoodBg else BadBg) {
            Text(
                if (result.passed) "نجحت 🎉" else "لم تنجح هذه المرة",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (result.passed) Good else Bad,
            )
            Text("المجموع: ${result.overall}%")
        }
        Panel {
            scores.forEach { (skill, score) ->
                Text(
                    "${skillNames.getValue(skill)}: $score%",
                    color = if (score < ExamRules.SKILL_MIN) Bad else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        if (weakUnits.isNotEmpty()) {
            Heading("راجع هذه الوحدات")
            weakUnits.forEach { (unit, mistakes) ->
                val title = level.units.first { it.id == unit }.title
                Text("الوحدة $unit: $title (أخطاء: $mistakes)")
            }
        }
    }
}
