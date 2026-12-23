package com.qavelyth.app

/** Skills scored automatically in the level exam. Writing and speaking tasks that
 *  cannot be graded reliably offline are self-assessed and are not part of this score. */
enum class Skill { VOCABULARY, GRAMMAR, READING, LISTENING, COMMUNICATION, CONTROLLED_WRITING }

data class ExamResult(val overall: Int, val weakSkills: List<Skill>, val passed: Boolean)

object ExamRules {
    const val OVERALL_MIN = 75
    const val SKILL_MIN = 60

    /** @param scores percentage 0..100 for every skill. */
    fun evaluate(scores: Map<Skill, Int>): ExamResult {
        require(scores.keys.containsAll(Skill.entries)) { "Every skill needs a score" }
        require(scores.values.all { it in 0..100 }) { "Scores must be 0..100" }
        val total = Skill.entries.sumOf { scores.getValue(it) }
        val overall = total / Skill.entries.size
        val weak = Skill.entries.filter { scores.getValue(it) < SKILL_MIN }
        return ExamResult(overall, weak, overall >= OVERALL_MIN && weak.isEmpty())
    }
}
