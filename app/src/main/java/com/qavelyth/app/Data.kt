package com.qavelyth.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

fun <T> JSONArray.map(transform: (JSONObject) -> T): List<T> = List(length()) { transform(getJSONObject(it)) }
fun JSONArray.strings(): List<String> = List(length()) { getString(it) }

data class CourseUnit(val id: Int, val title: String, val lessons: List<Lesson>)
data class Lesson(val id: String, val title: String, val steps: List<JSONObject>)

class Level(val units: List<CourseUnit>, val exam: JSONObject, val topics: List<Topic>, val listening: List<JSONObject>)

fun loadA1(context: Context): Level {
    val text = context.assets.open("content/a1.json").bufferedReader().use { it.readText() }
    val root = JSONObject(text)
    val units = root.getJSONArray("units").map { unit ->
        CourseUnit(
            unit.getInt("id"),
            unit.getString("title"),
            unit.getJSONArray("lessons").map { lesson ->
                Lesson(lesson.getString("id"), lesson.getString("title"), lesson.getJSONArray("steps").map { it })
            },
        )
    }
    val topics = root.getJSONArray("topics").map { topic ->
        Topic(
            topic.getString("id"),
            topic.getString("title"),
            topic.getString("goal"),
            topic.getJSONArray("needs").strings(),
            topic.optJSONArray("canDo")?.strings().orEmpty(),
            topic.getJSONArray("parts").map { part ->
                TopicPart(
                    part.getString("title"),
                    part.getJSONArray("lessons").strings(),
                    part.getJSONArray("questions").map { it },
                )
            },
        )
    }
    return Level(units, root.getJSONObject("exam"), topics, root.getJSONArray("listening").map { it })
}

data class Progress(val step: Int = 0, val completed: Boolean = false, val bestScore: Int? = null)

/** User data lives apart from lesson content, so app updates never overwrite it. */
class ProgressStore(context: Context, name: String = "progress.db") : SQLiteOpenHelper(context, name, null, 4) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE lesson_progress (lesson_id TEXT PRIMARY KEY, step INTEGER NOT NULL, " +
                "completed INTEGER NOT NULL, best_score INTEGER)",
        )
        createMistakes(db)
        createCards(db)
        createPartScores(db)
    }

    /** Each version only adds to what is there; nothing the learner saved is rewritten. */
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createMistakes(db)
        if (oldVersion < 3) createCards(db)
        if (oldVersion < 4) createPartScores(db)
    }

    private fun createPartScores(db: SQLiteDatabase) =
        db.execSQL("CREATE TABLE grammar_parts (part_key TEXT PRIMARY KEY, best INTEGER NOT NULL)")

    fun partScores(): Map<String, Int> =
        readableDatabase.rawQuery("SELECT part_key, best FROM grammar_parts", null).use {
            buildMap { while (it.moveToNext()) put(it.getString(0), it.getInt(1)) }
        }

    /** A weaker attempt never lowers what was already shown. */
    fun savePartScore(key: String, score: Int) {
        val values = ContentValues().apply {
            put("part_key", key)
            put("best", maxOf(score, partScores()[key] ?: 0))
        }
        writableDatabase.insertWithOnConflict("grammar_parts", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun createCards(db: SQLiteDatabase) = db.execSQL(
        "CREATE TABLE cards (card_id TEXT PRIMARY KEY, due INTEGER NOT NULL, interval INTEGER NOT NULL, " +
            "ease INTEGER NOT NULL, reps INTEGER NOT NULL, lapses INTEGER NOT NULL)",
    )

    fun cards(): Map<String, Card> =
        readableDatabase.rawQuery("SELECT card_id, due, interval, ease, reps, lapses FROM cards", null).use {
            buildMap {
                while (it.moveToNext()) {
                    put(it.getString(0), Card(it.getLong(1), it.getInt(2), it.getInt(3), it.getInt(4), it.getInt(5)))
                }
            }
        }

    fun saveCard(id: String, card: Card) {
        val values = ContentValues().apply {
            put("card_id", id)
            put("due", card.due)
            put("interval", card.interval)
            put("ease", card.ease)
            put("reps", card.reps)
            put("lapses", card.lapses)
        }
        writableDatabase.insertWithOnConflict("cards", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun createMistakes(db: SQLiteDatabase) = db.execSQL(
        "CREATE TABLE mistakes (question_key TEXT PRIMARY KEY, question TEXT NOT NULL, source TEXT NOT NULL, " +
            "category TEXT NOT NULL, given TEXT NOT NULL, times INTEGER NOT NULL, solved INTEGER NOT NULL, " +
            "last_at INTEGER NOT NULL)",
    )

    /** A wrong answer opens or reopens the mistake; a right one closes it. */
    fun answered(q: JSONObject, source: String, category: String, correct: Boolean, given: String) {
        val key = questionKey(q)
        if (correct) {
            writableDatabase.execSQL("UPDATE mistakes SET solved = 1 WHERE question_key = ?", arrayOf(key))
            return
        }
        val times = readableDatabase.rawQuery("SELECT times FROM mistakes WHERE question_key = ?", arrayOf(key))
            .use { if (it.moveToFirst()) it.getInt(0) else 0 }
        val values = ContentValues().apply {
            put("question_key", key)
            put("question", q.toString())
            put("source", source)
            put("category", category)
            put("given", given)
            put("times", times + 1)
            put("solved", 0)
            put("last_at", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("mistakes", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /** Mistakes still to be fixed, the most repeated first. */
    fun mistakes(): List<Mistake> = readableDatabase.rawQuery(
        "SELECT question_key, question, source, category, given, times FROM mistakes " +
            "WHERE solved = 0 ORDER BY times DESC, last_at DESC",
        null,
    ).use {
        buildList {
            while (it.moveToNext()) {
                add(Mistake(it.getString(0), JSONObject(it.getString(1)), it.getString(2), it.getString(3), it.getString(4), it.getInt(5)))
            }
        }
    }

    fun get(lessonId: String): Progress =
        readableDatabase.rawQuery(
            "SELECT step, completed, best_score FROM lesson_progress WHERE lesson_id = ?",
            arrayOf(lessonId),
        ).use {
            if (!it.moveToFirst()) Progress()
            else Progress(it.getInt(0), it.getInt(1) == 1, if (it.isNull(2)) null else it.getInt(2))
        }

    fun all(): Map<String, Progress> =
        readableDatabase.rawQuery("SELECT lesson_id, step, completed, best_score FROM lesson_progress", null).use {
            buildMap {
                while (it.moveToNext()) {
                    put(it.getString(0), Progress(it.getInt(1), it.getInt(2) == 1, if (it.isNull(3)) null else it.getInt(3)))
                }
            }
        }

    fun save(lessonId: String, progress: Progress) {
        val values = ContentValues().apply {
            put("lesson_id", lessonId)
            put("step", progress.step)
            put("completed", if (progress.completed) 1 else 0)
            put("best_score", progress.bestScore)
        }
        writableDatabase.insertWithOnConflict("lesson_progress", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }
}
