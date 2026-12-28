package com.qavelyth.app

/** Progress seen through the curriculum order. The screens read and write lessons only through this. */
class Course(private val store: ProgressStore, units: List<CourseUnit>) {
    val order: List<String> = units.flatMap { unit -> unit.lessons.map { it.id } }

    fun all(): Map<String, Progress> = store.all()
    fun completed(): Set<String> = all().filterValues { it.completed }.keys
    fun get(id: String): Progress = store.get(id)
    fun canOpen(id: String): Boolean = Progression.isOpen(order, completed(), id)
    fun current(): String? = Progression.current(order, completed())
    fun examOpen(): Boolean = Progression.allDone(order, completed())

    fun answered(q: org.json.JSONObject, source: String, category: String, correct: Boolean, given: String) =
        store.answered(q, source, category, correct, given)
    fun mistakes(): List<Mistake> = store.mistakes()
    fun cards(): Map<String, Card> = store.cards()
    fun grade(id: String, card: Card) = store.saveCard(id, card)
    fun partScores(): Map<String, Int> = store.partScores()
    fun savePartScore(key: String, score: Int) = store.savePartScore(key, score)

    /**
     * Refuses locked lessons. A lesson counts as finished only with a passing quiz score,
     * stays finished once it is, and never loses its best score.
     */
    fun save(id: String, next: Progress): Boolean {
        if (!canOpen(id)) return false
        val old = store.get(id)
        val best = listOfNotNull(old.bestScore, next.bestScore).maxOrNull()
        val completed = old.completed || (next.completed && (best ?: 0) >= ExamRules.SKILL_MIN)
        store.save(id, Progress(next.step, completed, best))
        return true
    }
}
