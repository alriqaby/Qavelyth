package com.qavelyth.app

/** The order of the curriculum decides what is open: everything finished, plus the first unfinished lesson. */
object Progression {
    fun current(order: List<String>, completed: Set<String>): String? = order.firstOrNull { it !in completed }

    fun isOpen(order: List<String>, completed: Set<String>, id: String): Boolean =
        id in order && (id in completed || id == current(order, completed))

    fun allDone(order: List<String>, completed: Set<String>): Boolean =
        order.isNotEmpty() && order.all { it in completed }
}
