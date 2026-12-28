package com.qavelyth.app

import org.json.JSONObject

/** A question the learner got wrong. The question itself is kept, so a content update cannot orphan it. */
data class Mistake(
    val key: String,
    val question: JSONObject,
    val source: String,
    val category: String,
    val given: String,
    val times: Int,
)

/** Identifies a question by what it asks and what it expects, since lesson questions carry no id. */
fun questionKey(q: JSONObject): String {
    val expected = if (q.getString("type") == "choice") {
        q.getJSONArray("options").getString(q.getInt("answer"))
    } else {
        q.getString("answer")
    }
    return listOf(q.getString("prompt"), q.optString("show"), q.optString("en"), expected).joinToString("|")
}

fun correctAnswer(q: JSONObject): String =
    if (q.getString("type") == "choice") q.getJSONArray("options").getString(q.getInt("answer")) else q.getString("answer")

fun categoryOf(q: JSONObject, stepType: String): String = when {
    stepType == "story" -> "القراءة"
    q.optString("audio").isNotEmpty() -> "الاستماع"
    q.getString("type") == "order" -> "ترتيب الجمل"
    else -> "المفردات والقواعد"
}
