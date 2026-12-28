package com.qavelyth.app

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag

enum class ThemeChoice(val label: String) { SYSTEM("حسب الجهاز"), LIGHT("فاتح"), DARK("ليلي") }

private val speeds = listOf("أبطأ" to 0.85f, "عادي" to 1f, "أسرع" to 1.15f)

/** The few things the learner can change. Each one takes effect at once. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private var themeState by mutableStateOf(
        ThemeChoice.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: ThemeChoice.SYSTEM,
    )
    private var speedState by mutableStateOf(prefs.getFloat("speed", 1f))
    private var translateState by mutableStateOf(prefs.getBoolean("translate", true))

    var theme: ThemeChoice
        get() = themeState
        set(value) { themeState = value; prefs.edit().putString("theme", value.name).apply() }
    var speed: Float
        get() = speedState
        set(value) { speedState = value; prefs.edit().putFloat("speed", value).apply() }
    var translate: Boolean
        get() = translateState
        set(value) { translateState = value; prefs.edit().putBoolean("translate", value).apply() }
}

@Composable
fun SettingsScreen(settings: Settings, back: () -> Unit) = Page("الإعدادات", back) {
    val context = LocalContext.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    SectionTitle("المظهر")
    Panel {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.small)) {
            ThemeChoice.entries.forEach { choice ->
                FilterChip(
                    settings.theme == choice, { settings.theme = choice }, { Text(choice.label) },
                    Modifier.testTag("theme_${choice.name}"),
                )
            }
        }
    }
    SectionTitle("الصوت")
    Panel {
        Text("سرعة التسجيلات")
        Row(horizontalArrangement = Arrangement.spacedBy(Space.small)) {
            speeds.forEach { (label, speed) ->
                FilterChip(settings.speed == speed, { settings.speed = speed }, { Text(label) })
            }
        }
    }
    SectionTitle("الدروس")
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("إظهار الترجمة عند فتح الدرس", Modifier.weight(1f))
            Switch(settings.translate, { settings.translate = it })
        }
    }
    SectionTitle("عن التطبيق")
    Panel(Modifier.fillMaxWidth()) {
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
        Text("Qavelyth · الإصدار $version")
        Text("يعمل دون إنترنت، وتقدمك محفوظ على جهازك فقط.", color = muted)
        Text("الأصوات الأمريكية مولّدة بنموذج Kokoro-82M (رخصة Apache 2.0).", color = muted)
    }
}
