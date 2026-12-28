package com.qavelyth.app

import org.json.JSONObject

/** One part of a grammar rule: the lessons that teach it and the questions that check it. */
data class TopicPart(val title: String, val lessons: List<String>, val questions: List<JSONObject>)

/** A whole grammar rule, which may be taught over several lessons. */
data class Topic(
    val id: String,
    val title: String,
    val goal: String,
    val needs: List<String>,
    val canDo: List<String>,
    val parts: List<TopicPart>,
) {
    val source get() = "grammar:$id"
    fun key(part: Int) = "$id/${parts[part].title}"
}

enum class TopicStatus { NEW, LEARNING, READY, COMPLETE, MASTERED }

/**
 * Finishing lessons, finishing a rule and mastering it are three different things.
 * A rule is complete once every part is learned and passed in its assessment, and mastered
 * once every part was answered in full with no mistake from it still open.
 */
object Topics {
    const val PASS = 75

    fun learned(part: TopicPart, completed: Set<String>) = part.lessons.all { it in completed }

    /** [best] holds each part's best assessment score, null when never taken. */
    fun status(topic: Topic, completed: Set<String>, best: List<Int?>, openMistakes: Boolean): TopicStatus {
        val taught = topic.parts.all { learned(it, completed) }
        return when {
            taught && best.all { it == 100 } && !openMistakes -> TopicStatus.MASTERED
            taught && best.all { (it ?: 0) >= PASS } -> TopicStatus.COMPLETE
            taught -> TopicStatus.READY
            topic.parts.any { part -> part.lessons.any { it in completed } } -> TopicStatus.LEARNING
            else -> TopicStatus.NEW
        }
    }

    /** The parts an assessment asks about: those not passed, else those not perfect, else all of them. */
    fun toAssess(best: List<Int?>): List<Int> {
        val all = best.indices.toList()
        return all.filter { (best[it] ?: 0) < PASS }
            .ifEmpty { all.filter { best[it] != 100 } }
            .ifEmpty { all }
    }
}
