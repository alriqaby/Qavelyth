package com.qavelyth.app

/** How one translated line compares with the right ways of saying it. Pure Kotlin, so it is unit tested. */
sealed interface Verdict {
    /** The words are right; [notes] mention capitals and the closing mark, which do not count against it. */
    data class Right(val notes: List<String>) : Verdict

    /** Near one of the answers: [problems] point at the words to look at. */
    data class Close(val problems: List<String>) : Verdict

    /** Too far from every answer to point at single words. */
    data object Different : Verdict
}

private val ONES = listOf(
    "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve",
    "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen",
)
private val TENS = listOf("twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")

/** Different words for the same thing that every line accepts. */
private val SAME = mapOf(
    "mom" to "mother", "dad" to "father", "grandma" to "grandmother", "grandpa" to "grandfather",
    "okay" to "ok", "tv" to "television",
)

private fun number(n: Int): String? = when {
    n in 0..19 -> ONES[n]
    n in 20..99 -> TENS[n / 10 - 2] + if (n % 10 == 0) "" else " " + ONES[n % 10]
    n == 100 -> "one hundred"
    else -> null
}

private fun plainApostrophes(text: String) = text.replace(Regex("[’‘ʼ´`]"), "'")

/** The words of a sentence with contractions, digits and family nicknames written one way. */
fun translationWords(text: String): List<String> {
    val opened = plainApostrophes(text).lowercase()
        .replace(Regex("\\bcan't\\b|\\bcannot\\b"), "can not")
        .replace(Regex("\\bwon't\\b"), "will not")
        .replace(Regex("n't\\b"), " not")
        .replace(Regex("\\bi'm\\b"), "i am")
        .replace(Regex("'re\\b"), " are")
        .replace(Regex("'ve\\b"), " have")
        .replace(Regex("'ll\\b"), " will")
        .replace(Regex("'d\\b"), " would")
        .replace(Regex("\\b(he|she|it|that|there|what|where|who|how|here)'s\\b"), "$1 is")
    return Regex("[\\p{L}\\p{N}']+").findAll(opened)
        .map { it.value.trim('\'') }.filter { it.isNotEmpty() }
        .flatMap { word ->
            val spelled = word.toIntOrNull()?.let(::number)
            spelled?.split(" ") ?: listOf(SAME[word] ?: word)
        }.toList()
}

private fun shown(word: String) = "\u2066" + (if (word == "i") "I" else word) + "\u2069"

private data class Alignment(val cost: Int, val matches: Int, val problems: List<String>)

/** The fewest word changes that turn what was typed into the answer, described in Arabic. */
private fun align(typed: List<String>, answer: List<String>): Alignment {
    val cost = Array(typed.size + 1) { IntArray(answer.size + 1) }
    for (i in 0..typed.size) cost[i][0] = i
    for (j in 0..answer.size) cost[0][j] = j
    for (i in 1..typed.size) {
        for (j in 1..answer.size) {
            val change = cost[i - 1][j - 1] + if (typed[i - 1] == answer[j - 1]) 0 else 1
            cost[i][j] = minOf(change, cost[i - 1][j] + 1, cost[i][j - 1] + 1)
        }
    }
    var i = typed.size
    var j = answer.size
    var matches = 0
    val problems = ArrayDeque<String>()
    while (i > 0 || j > 0) {
        if (i > 0 && j > 0 && typed[i - 1] == answer[j - 1] && cost[i][j] == cost[i - 1][j - 1]) {
            matches++
            i--
            j--
        } else if (i > 0 && j > 0 && cost[i][j] == cost[i - 1][j - 1] + 1) {
            problems.addFirst("راجع هذه الكلمة: ${shown(typed[i - 1])}")
            i--
            j--
        } else if (i > 0 && cost[i][j] == cost[i - 1][j] + 1) {
            problems.addFirst("كلمة زائدة: ${shown(typed[i - 1])}")
            i--
        } else {
            problems.addFirst(if (i == 0) "تنقصك كلمة في أول الجملة." else "تنقصك كلمة بعد ${shown(typed[i - 1])}")
            j--
        }
    }
    return Alignment(cost[typed.size][answer.size], matches, problems.toList())
}

private fun capitalNotes(typed: String, model: String): List<String> {
    val word = Regex("[A-Za-z']+")
    val written = word.findAll(plainApostrophes(typed)).map { it.value }.toList()
    // Words the model capitalizes wherever they stand: names, days, months, "I".
    val capitals = word.findAll(model).drop(1).map { it.value }.filter { it.first().isUpperCase() }.toSet()
    return buildList {
        val first = typed.trim().firstOrNull()
        if (first != null && first.isLowerCase()) add("ابدأ الجملة بحرف كبير.")
        capitals.forEach { right ->
            if (written.drop(1).any { it != right && it.equals(right, ignoreCase = true) && it.first().isLowerCase() }) {
                add("${shown(right)} تُكتب بحرف كبير.")
            }
        }
        val mark = model.last()
        if (mark in ".?!" && typed.trim().lastOrNull() != mark) {
            add(if (mark == '?') "أنهِ السؤال بعلامة استفهام." else "أنهِ الجملة بنقطة.")
        }
    }
}

/** Compares [typed] with every accepted sentence; the first of [accept] is the model. */
fun checkTranslation(typed: String, accept: List<String>): Verdict {
    val words = translationWords(typed)
    var best: Alignment? = null
    var size = 0
    for (sentence in accept) {
        val answer = translationWords(sentence)
        if (words == answer) return Verdict.Right(capitalNotes(typed, sentence))
        val alignment = align(words, answer)
        if (best == null || alignment.cost < best.cost) {
            best = alignment
            size = answer.size
        }
    }
    val near = best ?: return Verdict.Different
    val sorted = words.sorted()
    if (accept.any { translationWords(it).sorted() == sorted }) {
        return Verdict.Close(listOf("الكلمات صحيحة، راجع ترتيبها."))
    }
    if (near.matches == 0 || near.cost > maxOf(2, size / 2)) return Verdict.Different
    return Verdict.Close(near.problems)
}
