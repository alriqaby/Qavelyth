package com.qavelyth.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import org.json.JSONObject
import java.io.File

private const val PER_SESSION = 8
private const val MAX_MILLIS = 15_000

/** Sentences of the finished lessons: what was said in their conversations and their model sentences. */
fun spokenSentences(units: List<CourseUnit>, completed: Set<String>): List<JSONObject> =
    units.flatMap { it.lessons }.filter { it.id in completed }
        .flatMap { it.steps }
        .flatMap { step ->
            when (step.getString("type")) {
                "dialogue" -> step.getJSONArray("lines").map { it }
                "grammar" -> step.getJSONArray("examples").map { it }
                else -> emptyList()
            }
        }
        .distinctBy { it.getString("audio") }

/**
 * One take of the learner's voice, kept in the cache only until the next sentence.
 * Every call may fail on a device without a usable microphone, so each one reports it.
 */
private class Take(private val context: Context, private val stopped: () -> Unit) {
    private val file = File(context.cacheDir, "speaking.m4a")
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null

    fun start(): Boolean {
        drop()
        return runCatching {
            @Suppress("DEPRECATION")
            val next = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
            recorder = next
            next.setAudioSource(MediaRecorder.AudioSource.MIC)
            next.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            next.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            next.setMaxDuration(MAX_MILLIS)
            next.setOutputFile(file.absolutePath)
            next.setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) stopped()
            }
            next.prepare()
            next.start()
        }.onFailure {
            Log.e("Qavelyth", "Cannot record", it)
            drop()
        }.isSuccess
    }

    /** True when there is something to play back. */
    fun stop(): Boolean {
        val current = recorder ?: return false
        recorder = null
        // stop() throws when nothing was captured.
        val ok = runCatching { current.stop() }.isSuccess
        current.release()
        if (!ok) file.delete()
        return ok && file.length() > 0
    }

    fun play(): Boolean {
        player?.release()
        return runCatching {
            val next = MediaPlayer()
            player = next
            next.setDataSource(file.absolutePath)
            next.prepare()
            next.start()
        }.onFailure { Log.e("Qavelyth", "Cannot play the recording", it) }.isSuccess
    }

    fun drop() {
        recorder?.release()
        recorder = null
        player?.release()
        player = null
        file.delete()
    }
}

/** Listen, say it, hear yourself beside the original. The learner judges; nothing is scored. */
@Composable
fun SpeakingScreen(units: List<CourseUnit>, course: Course, audio: AudioPlayer, back: () -> Unit) {
    val context = LocalContext.current
    var queue by remember { mutableStateOf(spokenSentences(units, course.completed()).shuffled().take(PER_SESSION)) }
    var recording by remember { mutableStateOf(false) }
    var recorded by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var said by remember { mutableStateOf(0) }
    val take = remember {
        lateinit var created: Take
        created = Take(context.applicationContext) {
            recording = false
            recorded = created.stop()
        }
        created
    }

    DisposableEffect(Unit) {
        val lifecycle = (context as ComponentActivity).lifecycle
        // Leaving the app ends the recording.
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && recording) {
                recording = false
                recorded = take.stop()
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            take.drop()
        }
    }

    fun record() {
        audio.release()
        recorded = false
        recording = take.start()
        problem = if (recording) null else "تعذر التسجيل. تأكد أن الميكروفون يعمل."
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) record()
        else problem = "بدون إذن الميكروفون لا يمكن التسجيل. تقدر تستمع وتردد بصوتك."
    }

    fun next(again: Boolean) {
        audio.release()
        take.drop()
        recording = false
        recorded = false
        problem = null
        said++
        // A sentence that still needs practice comes round again before the session ends.
        queue = queue.drop(1) + if (again) listOf(queue.first()) else emptyList()
    }

    val sentence = queue.firstOrNull()
    Page(
        title = "تدريب التحدث",
        back = back,
        bottom = if (sentence == null) null else {
            {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.small)) {
                    OutlinedButton({ next(true) }, Modifier.weight(1f).testTag("speak_again"), enabled = !recording) {
                        Text("أعدها لاحقاً")
                    }
                    MainButton("التالي", Modifier.weight(1f).testTag("speak_next"), enabled = !recording) { next(false) }
                }
            }
        },
    ) {
        if (sentence == null) {
            Panel {
                Text(
                    if (said > 0) "خلص تدريب هذه الجلسة 👍" else "أكمل درساً أولاً لتظهر جمله هنا.",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            return@Page
        }
        Text("باقي في الجلسة: ${queue.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("١. استمع. ٢. سجّل الجملة بصوتك. ٣. قارن بين الصوتين.")
        English {
            Panel {
                Text(sentence.getString("en"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Translation(sentence.getString("ar"))
                // Playing the original while recording would be recorded too.
                if (!recording) ListenButtons(sentence.getString("audio"), audio)
            }
        }
        MainButton(
            when {
                recording -> "أوقف التسجيل"
                recorded -> "سجّل مرة ثانية"
                else -> "سجّل صوتك"
            },
            Modifier.fillMaxWidth().testTag("speak_record"),
        ) {
            when {
                recording -> {
                    recording = false
                    recorded = take.stop()
                    if (!recorded) problem = "التسجيل قصير جداً. حاول مرة ثانية."
                }
                context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> record()
                else -> permission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
        if (recorded) {
            OutlinedButton(
                {
                    audio.release()
                    if (!take.play()) problem = "تعذر تشغيل تسجيلك."
                },
                Modifier.fillMaxWidth().testTag("speak_mine"),
            ) { Text("استمع لتسجيلك") }
        }
        problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Text(
            "لا يعطيك التطبيق درجة على النطق؛ أنت تقارن بأذنك. تسجيلك يبقى في جهازك ويُحذف عند الانتقال.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
