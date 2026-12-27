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

class Level(val units: List<CourseUnit>, val exam: JSONObject)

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
    return Level(units, root.getJSONObject("exam"))
}

data class Progress(val step: Int = 0, val completed: Boolean = false, val bestScore: Int? = null)

/** User data lives apart from lesson content, so app updates never overwrite it. */
class ProgressStore(context: Context) : SQLiteOpenHelper(context, "progress.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE lesson_progress (lesson_id TEXT PRIMARY KEY, step INTEGER NOT NULL, " +
                "completed INTEGER NOT NULL, best_score INTEGER)",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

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
