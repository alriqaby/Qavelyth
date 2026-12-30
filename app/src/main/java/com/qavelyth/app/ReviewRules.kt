package com.qavelyth.app

/** How a word is asked. Each success moves it one step from recognising it towards using it. */
enum class Exercise { CHOOSE, WRITE, LISTEN, SENTENCE }

fun exerciseFor(card: Card?): Exercise = when (card?.reps ?: 0) {
    0 -> Exercise.CHOOSE
    1 -> Exercise.WRITE
    2 -> Exercise.LISTEN
    else -> Exercise.SENTENCE
}

/** NEARLY is one slip of the fingers in a longer word: the learner may try again without losing anything. */
enum class WordAnswer { RIGHT, NEARLY, WRONG }

/** Words that sound like another word, so hearing them alone is not enough. */
val SOUND_ALIKES = setOf(
    "to", "too", "two", "for", "four", "by", "buy", "bye", "here", "hear", "see", "sea", "son", "sun", "i", "eye",
    "write", "right", "know", "no", "there", "their", "your", "wear", "where", "meet", "meat", "week", "weak",
    "ate", "eight", "one", "won",
)

private val LEADING = Regex("^(a|an|the|to) ")

private fun plainWord(text: String) = text.replace(Regex("[’‘ʼ´`]"), "'").lowercase()
    .replace(Regex("\\s+"), " ").trim().trimEnd('.', '!', '?', ',').trim()

/** True when one change, or one swap of neighbouring letters, turns [a] into [b]. */
private fun oneSlip(a: String, b: String): Boolean {
    if (a == b) return false
    if (a.length == b.length) {
        val wrong = a.indices.filter { a[it] != b[it] }
        return wrong.size == 1 ||
            (wrong.size == 2 && wrong[1] == wrong[0] + 1 && a[wrong[0]] == b[wrong[1]] && a[wrong[1]] == b[wrong[0]])
    }
    val (short, long) = if (a.length < b.length) a to b else b to a
    return long.length == short.length + 1 && long.indices.any { long.removeRange(it, it + 1) == short }
}

/** [accept] holds every word that answers the question, the one being reviewed first. */
fun checkWord(typed: String, accept: List<String>): WordAnswer {
    val written = plainWord(typed)
    val answers = accept.map(::plainWord)
    if (answers.any { written == it || written.replace(LEADING, "") == it }) return WordAnswer.RIGHT
    return if (answers.any { it.length >= 4 && oneSlip(written, it) }) WordAnswer.NEARLY else WordAnswer.WRONG
}
