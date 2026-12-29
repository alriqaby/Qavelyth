package com.qavelyth.app

import android.content.Context

/** One thing to look at in a learner's text: where it is, what to tell them, and what would fix it. */
data class Note(val start: Int, val end: Int, val message: String, val fixes: List<String>)

private const val LRI = '\u2066'
private const val PDI = '\u2069'
private fun en(word: String) = "$LRI$word$PDI"

private data class Token(val start: Int, val end: Int, val raw: String) {
    val word = raw.replace('’', '\'').replace('‘', '\'').replace('ʼ', '\'').replace('´', '\'').replace('`', '\'')
    val lower = word.lowercase()
}

private val CONTRACTIONS = setOf(
    "i'm", "i've", "i'd", "i'll", "you're", "you've", "you'd", "you'll", "he's", "he'd", "he'll", "she's", "she'd",
    "she'll", "it's", "it'd", "it'll", "we're", "we've", "we'd", "we'll", "they're", "they've", "they'd", "they'll",
    "that's", "that'd", "that'll", "there's", "there'd", "there'll", "there're", "here's", "what's", "what're",
    "what'll", "where's", "where'd", "who's", "who'd", "who'll", "who're", "who've", "how's", "how're", "how'd",
    "when's", "why's", "let's", "isn't", "aren't", "wasn't", "weren't", "don't", "doesn't", "didn't", "can't",
    "couldn't", "won't", "wouldn't", "shouldn't", "mustn't", "needn't", "haven't", "hasn't", "hadn't", "mightn't",
    "shan't", "ain't", "o'clock", "y'all", "ma'am", "could've", "would've", "should've", "might've", "must've",
)

/** Contractions typed without their apostrophe. Words that are also real words ("its", "were") are left alone. */
private val NO_APOSTROPHE = mapOf(
    "im" to "I'm", "ive" to "I've", "youre" to "you're", "youve" to "you've", "youll" to "you'll",
    "youd" to "you'd", "hes" to "he's", "shes" to "she's", "theyre" to "they're", "theyve" to "they've",
    "theyll" to "they'll", "weve" to "we've", "thats" to "that's", "whats" to "what's", "theres" to "there's",
    "wheres" to "where's", "isnt" to "isn't", "arent" to "aren't", "wasnt" to "wasn't", "werent" to "weren't",
    "dont" to "don't", "doesnt" to "doesn't", "didnt" to "didn't", "cant" to "can't", "couldnt" to "couldn't",
    "wont" to "won't", "wouldnt" to "wouldn't", "shouldnt" to "shouldn't", "havent" to "haven't",
    "hasnt" to "hasn't", "hadnt" to "hadn't", "oclock" to "o'clock",
)

private val RUN_TOGETHER = mapOf("alot" to "a lot", "infront" to "in front", "nextto" to "next to", "eachother" to "each other")

/** Names a learner here is likely to write that an American dictionary does not hold. */
val LOCAL_NAMES = listOf(
    "Jeddah", "Riyadh", "Makkah", "Mecca", "Madinah", "Medina", "Dammam", "Taif", "Tabuk", "Abha", "Jazan", "Khobar",
    "Sanaa", "Aden", "Taiz", "Yemen", "Yemeni", "Saudi", "Arabia", "Omar", "Noor", "Nora", "Lina", "Sara", "Sarah",
    "Mohammed", "Mohammad", "Muhammad", "Ahmed", "Ahmad", "Abdullah", "Abdulaziz", "Khalid", "Fahad", "Faisal",
    "Yousef", "Yusuf", "Ibrahim", "Hassan", "Hussein", "Fatima", "Aisha", "Maha", "Reem", "Huda", "Amal", "Sami",
    "Ramadan", "Eid", "Quran", "Hajj", "Umrah", "kabsa", "mandi",
)

/** Everyday spellings the dictionary lacks. */
private val ALSO_WORDS = listOf("ok")

/** Words that are said twice on purpose, as when reading out a phone number. */
private val MAY_REPEAT = setOf(
    "had", "that", "very", "so", "no", "bye", "oh", "zero", "one", "two", "three", "four", "five", "six",
    "seven", "eight", "nine",
)

private val VERBS = mapOf(
    "like" to "likes", "love" to "loves", "want" to "wants", "need" to "needs", "go" to "goes", "work" to "works",
    "live" to "lives", "play" to "plays", "study" to "studies", "eat" to "eats", "drink" to "drinks",
    "speak" to "speaks", "wake" to "wakes", "get" to "gets", "take" to "takes", "make" to "makes",
    "watch" to "watches", "visit" to "visits", "sleep" to "sleeps", "walk" to "walks", "start" to "starts",
    "leave" to "leaves", "teach" to "teaches", "enjoy" to "enjoys", "write" to "writes", "help" to "helps",
)

/**
 * Offline spelling check with a few grammar rules. It knows words, not meaning: a real word in the wrong
 * place passes, and only the common beginner mistakes below are noticed.
 *
 * [dictionary] is one word a line; a leading "!" marks a word that is accepted but never suggested.
 * [studied] are words from the lessons: always accepted, and suggested first.
 */
class Speller(dictionary: Sequence<String>, studied: Collection<String> = emptyList()) {
    // One table keeps memory small for old phones: small-letter key to the way the word is written.
    private val forms = HashMap<String, String>(230_000)
    private val hidden = HashSet<String>()
    private val preferred = HashSet<String>()

    init {
        fun add(word: String, unsuggested: Boolean) {
            val low = word.lowercase()
            val old = forms[low]
            if (old == null || word == low) forms[low] = if (word == low) low else word
            if (!unsuggested) hidden -= low else if (old == null) hidden += low
        }
        dictionary.filter { it.isNotEmpty() }.forEach { add(it.removePrefix("!"), it.startsWith("!")) }
        (LOCAL_NAMES + ALSO_WORDS).forEach { add(it, false) }
        studied.forEach {
            val low = it.lowercase()
            preferred += low
            if (low !in forms) add(it, false)
        }
    }

    /** The capital-letter spelling of a word that is never written small. */
    private fun capitalForm(low: String) = forms[low]?.takeIf { it != low }

    fun check(text: String): List<Note> {
        val tokens = Regex("[\\p{L}\\p{N}]+(?:['’‘ʼ´`][\\p{L}]+)*['’]?").findAll(text)
            .map { Token(it.range.first, it.range.last + 1, it.value) }.toList()
        val notes = tokens.mapNotNull(::spelling).toMutableList()
        val taken = notes.map { it.start }.toSet()
        notes += grammar(text, tokens).filter { it.start !in taken }
        return notes.sortedBy { it.start }
    }

    /** True when the word is right as typed, capitals included. */
    private fun known(word: String): Boolean {
        val low = word.lowercase()
        val form = forms[low] ?: return false
        return form == low || form == word || word.first().isUpperCase()
    }

    private fun spelling(token: Token): Note? {
        val word = token.word.trimEnd('\'')
        val low = word.lowercase()
        val end = token.start + word.length
        fun note(message: String, fixes: List<String>) = Note(token.start, end, message, fixes)
        // Numbers, and words with letters outside English (é, Arabic), are not judged.
        if (word.any { it.isDigit() || (it.isLetter() && it !in 'a'..'z' && it !in 'A'..'Z') }) return null
        if (word == "i") return note("الضمير ${en("I")} يُكتب بحرف كبير.", listOf("I"))
        NO_APOSTROPHE[low]?.let {
            return note("${en(word)}: ينقصها الفاصلة العليا.", listOf(cased(it, word)))
        }
        RUN_TOGETHER[low]?.let { return note("${en(word)}: تُكتب منفصلة.", listOf(cased(it, word))) }
        if ('\'' in word) {
            if (low in CONTRACTIONS) return null
            val base = word.substringBefore('\'')
            if (low.endsWith("'s") && known(base)) return null
            if (low.endsWith("'s") && capitalForm(base.lowercase()) != null) {
                return note("${en(word)}: الاسم يبدأ بحرف كبير.", listOf(capital(word)))
            }
            val bare = low.replace("'", "")
            val fix = NO_APOSTROPHE[bare] ?: CONTRACTIONS.firstOrNull { it.replace("'", "") == bare }
            return note(
                "${en(word)}: اختصار غير صحيح.",
                if (fix != null) listOf(cased(fix, word)) else suggestions(bare).map { cased(it, word) },
            )
        }
        // The dictionary also holds a rare small-letter "english"; a learner means the language.
        if (word == "english") return note("${en(word)}: تبدأ بحرف كبير.", listOf("English"))
        if (known(word)) return null
        capitalForm(low)?.let { return note("${en(word)}: تبدأ بحرف كبير.", listOf(it)) }
        val fixes = suggestions(low).map { cased(it, word) }
        val message = if (word.first().isUpperCase()) {
            "${en(word)}: لا أعرف هذه الكلمة. إن كانت اسماً فتجاهل التنبيه."
        } else {
            "${en(word)}: تأكد من الإملاء."
        }
        return note(message, fixes)
    }

    private fun capital(word: String) = word.replaceFirstChar { it.uppercaseChar() }

    private fun cased(fix: String, typed: String) =
        if (typed.first().isUpperCase()) capital(fix) else fix

    /** Words one slip away, or two when nothing is that close; the likeliest slips and studied words first. */
    private fun suggestions(word: String): List<String> {
        if (word.length < 2 || word.length > 20) return emptyList()
        val found = HashMap<String, Int>()
        fun offer(candidate: String, cost: Int) {
            if (candidate in hidden) return
            val form = forms[candidate] ?: return
            val score = cost + (if (candidate in preferred) 0 else 6) + (if (candidate.first() == word.first()) 0 else 5)
            found.merge(form, score, ::minOf)
        }
        val near = edits(word)
        near.forEach { (candidate, cost) -> offer(candidate, cost) }
        if (found.isEmpty() && word.length >= 4) {
            near.forEach { (first, cost) -> edits(first).forEach { (second, more) -> offer(second, cost + more) } }
        }
        return found.entries.sortedWith(compareBy({ it.value }, { it.key.length }, { it.key })).map { it.key }.take(3)
    }

    private fun edits(word: String): List<Pair<String, Int>> = buildList {
        for (i in 0..word.length) {
            val head = word.substring(0, i)
            val tail = word.substring(i)
            if (tail.length > 1) add(head + tail[1] + tail[0] + tail.substring(2) to 0)
            if (tail.isNotEmpty()) {
                val doubled = i > 0 && word[i - 1] == tail[0]
                add(head + tail.substring(1) to if (doubled) 1 else 3)
                for (c in 'a'..'z') {
                    if (c != tail[0]) add(head + c + tail.substring(1) to if (c in "aeiou" && tail[0] in "aeiou") 2 else 4)
                }
            }
            for (c in 'a'..'z') {
                val doubling = (i > 0 && word[i - 1] == c) || (tail.isNotEmpty() && tail[0] == c)
                add(head + c + tail to if (doubling) 1 else 3)
            }
        }
    }

    private fun grammar(text: String, tokens: List<Token>): List<Note> {
        fun between(i: Int) = text.substring(tokens[i - 1].end, tokens[i].start)

        // A pronoun is surely the subject only where a clause begins: "you and I are" must not be flagged.
        fun startsClause(i: Int) = i == 0 || between(i).any { it in ".!?,;:\n" } ||
            tokens[i - 1].lower in setOf("but", "because", "so")

        return buildList {
            for (i in 0 until tokens.size - 1) {
                val first = tokens[i]
                val next = tokens[i + 1]
                if (between(i + 1).isBlank().not()) continue
                fun swap(right: String, why: String) =
                    add(Note(next.start, next.end, why, listOf(cased(right, next.word))))

                if (startsClause(i)) {
                    val single = first.lower in setOf("he", "she", "it")
                    val many = first.lower in setOf("you", "we", "they")
                    val me = first.lower == "i"
                    val pair = en("${first.word} ${next.word}")
                    when {
                        me && next.lower in setOf("is", "are") -> swap("am", "$pair: مع ${en("I")} نقول ${en("am")}.")
                        single && next.lower in setOf("am", "are") ->
                            swap("is", "$pair: مع ${en(first.word)} نقول ${en("is")}.")
                        many && next.lower in setOf("is", "am") ->
                            swap("are", "$pair: مع ${en(first.word)} نقول ${en("are")}.")
                        many && next.lower == "was" -> swap("were", "$pair: مع ${en(first.word)} نقول ${en("were")}.")
                        single && next.lower == "have" -> swap("has", "$pair: مع ${en(first.word)} نقول ${en("has")}.")
                        (me || many) && next.lower == "has" ->
                            swap("have", "$pair: مع ${en(first.word)} نقول ${en("have")}.")
                        single && next.lower == "don't" ->
                            swap("doesn't", "$pair: مع ${en(first.word)} نقول ${en("doesn't")}.")
                        (me || many) && next.lower == "doesn't" ->
                            swap("don't", "$pair: مع ${en(first.word)} نقول ${en("don't")}.")
                        single && next.lower in VERBS ->
                            swap(VERBS.getValue(next.lower), "$pair: مع ${en(first.word)} نضيف ${en("s")} للفعل.")
                        (me || many) && next.lower in VERBS.values ->
                            swap(
                                VERBS.entries.first { it.value == next.lower }.key,
                                "$pair: مع ${en(first.word)} يأتي الفعل بدون ${en("s")}.",
                            )
                    }
                }

                // Only small-letter words: names and abbreviations follow their sound, not their spelling.
                val plain = next.word == next.lower && next.lower.length > 1 && next.lower !in setOf("and", "or")
                val vowel = next.lower.first() in "aeiou"
                val soundsConsonant = listOf("uni", "use", "usu", "eu", "one", "once").any { next.lower.startsWith(it) }
                val soundsVowel = listOf("hour", "honest", "honor").any { next.lower.startsWith(it) }
                if (first.lower == "a" && plain && ((vowel && !soundsConsonant) || soundsVowel)) {
                    add(Note(first.start, first.end, "قبل ${en(next.word)} نقول ${en("an")}.", listOf(cased("an", first.word))))
                }
                if (first.lower == "an" && plain && !vowel && !soundsVowel) {
                    add(Note(first.start, first.end, "قبل ${en(next.word)} نقول ${en("a")}.", listOf(cased("a", first.word))))
                }
                if (first.lower == next.lower && first.lower !in MAY_REPEAT) {
                    add(Note(first.end, next.end, "${en(next.word)} مكررة.", listOf("")))
                }
            }
        }
    }

    companion object {
        private val SENTENCE = Regex("\"(?:en|model)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
        private val WORD = Regex("[A-Za-z]+")

        /**
         * The words of every correct English sentence in the content; question options are left out.
         * One line at a time: matching against the whole file exhausts the memory of an Android 8 phone.
         */
        fun studiedWords(content: Sequence<String>): Set<String> {
            val words = HashSet<String>()
            content.filter { "\"en\"" in it || "\"model\"" in it }.forEach { line ->
                SENTENCE.findAll(line).forEach { m ->
                    WORD.findAll(m.groupValues[1].replace("\\n", " ")).forEach { words += it.value }
                }
            }
            return words
        }

        @Volatile private var loaded: Speller? = null

        /** Reading the dictionary takes a moment; call it off the main thread. */
        @Synchronized
        fun get(context: Context): Speller = loaded ?: run {
            val studied = context.assets.open("content/a1.json").bufferedReader().useLines { studiedWords(it) }
            context.assets.open("spell/words.txt").bufferedReader().useLines { Speller(it, studied) }
        }.also { loaded = it }
    }
}
