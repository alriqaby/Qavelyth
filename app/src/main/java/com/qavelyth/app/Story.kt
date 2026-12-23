package com.qavelyth.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONObject

/** A short story: tap a word for its meaning, replay any sentence. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Story(step: JSONObject, translate: Boolean, audio: AudioPlayer) {
    val colors = MaterialTheme.colorScheme
    val glossary = step.getJSONObject("glossary")
    Text(step.getString("intro"), color = colors.onSurfaceVariant)
    step.getJSONArray("sentences").map { it }.forEach { sentence ->
        var tapped by rememberSaveable(sentence.getString("audio")) { mutableStateOf("") }
        English {
            Panel {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    sentence.getString("en").split(" ").forEach { token ->
                        val word = token.filter { it.isLetter() || it == '\'' }
                        Text(
                            token,
                            Modifier
                                .background(
                                    if (word == tapped) colors.primaryContainer else colors.surface,
                                    RoundedCornerShape(8.dp),
                                )
                                .clickable { tapped = word }
                                .padding(horizontal = 3.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                }
                if (tapped.isNotEmpty()) {
                    Column(Modifier.fillMaxWidth()) {
                        Text(tapped, color = colors.primary, fontWeight = FontWeight.Bold)
                        Translation(glossary.optString(tapped.lowercase()))
                    }
                }
                if (translate) Translation(sentence.getString("ar"))
                ListenButtons(sentence.getString("audio"), audio)
            }
        }
    }
}
