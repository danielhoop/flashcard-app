package com.danielhoop.cardlearning

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class LearningDatabase(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(database: SQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE learning_set (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL COLLATE NOCASE UNIQUE,
                question_language_tag TEXT NOT NULL,
                question_tts_engine TEXT NOT NULL,
                answer_language_tag TEXT NOT NULL,
                answer_tts_engine TEXT NOT NULL,
                tolerance_percent INTEGER NOT NULL,
                ignore_case INTEGER NOT NULL,
                strip_non_alphanumeric INTEGER NOT NULL DEFAULT 1,
                swap_question_answer INTEGER NOT NULL DEFAULT 0,
                show_correct_result INTEGER NOT NULL DEFAULT 0,
                last_error_count INTEGER
            )
            """.trimIndent(),
        )
        database.execSQL(
            """
            CREATE TABLE learning_card (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                set_id INTEGER NOT NULL,
                position INTEGER NOT NULL,
                question TEXT NOT NULL,
                answer TEXT NOT NULL,
                FOREIGN KEY(set_id) REFERENCES learning_set(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        database.execSQL(
            """
            CREATE TABLE timer_settings (
                id INTEGER PRIMARY KEY,
                minutes INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        database.execSQL(
            """
            CREATE TABLE timer_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                finished_at INTEGER NOT NULL,
                duration_minutes INTEGER NOT NULL,
                correct_answers INTEGER NOT NULL,
                answer_count INTEGER NOT NULL
            )
            """.trimIndent(),
        )
    }

    override fun onConfigure(database: SQLiteDatabase) {
        super.onConfigure(database)
        database.setForeignKeyConstraintsEnabled(true)
    }

    override fun onUpgrade(database: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            database.execSQL(
                "ALTER TABLE learning_set ADD COLUMN show_correct_result INTEGER NOT NULL DEFAULT 0",
            )
        }
    }

    fun loadSets(): List<LearningSet> {
        val cardsBySet = loadAllCards().groupBy { it.first }
        return readableDatabase.query(
            "learning_set",
            arrayOf(
                "id", "name", "question_language_tag", "question_tts_engine",
                "answer_language_tag", "answer_tts_engine", "tolerance_percent",
                "ignore_case", "strip_non_alphanumeric", "swap_question_answer",
                "show_correct_result", "last_error_count",
            ),
            null,
            null,
            null,
            null,
            "name COLLATE NOCASE ASC",
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(cursor.getColumnIndexOrThrow("id"))
                    val errorColumn = cursor.getColumnIndexOrThrow("last_error_count")
                    add(
                        LearningSet(
                            id = id,
                            name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                            questionLanguageTag = cursor.getString(
                                cursor.getColumnIndexOrThrow("question_language_tag"),
                            ),
                            questionTtsEngine = cursor.getString(
                                cursor.getColumnIndexOrThrow("question_tts_engine"),
                            ),
                            answerLanguageTag = cursor.getString(
                                cursor.getColumnIndexOrThrow("answer_language_tag"),
                            ),
                            answerTtsEngine = cursor.getString(
                                cursor.getColumnIndexOrThrow("answer_tts_engine"),
                            ),
                            tolerancePercent = cursor.getInt(
                                cursor.getColumnIndexOrThrow("tolerance_percent"),
                            ),
                            ignoreCase = cursor.getInt(
                                cursor.getColumnIndexOrThrow("ignore_case"),
                            ) != 0,
                            stripNonAlphanumeric = cursor.getInt(
                                cursor.getColumnIndexOrThrow("strip_non_alphanumeric"),
                            ) != 0,
                            swapQuestionAndAnswer = cursor.getInt(
                                cursor.getColumnIndexOrThrow("swap_question_answer"),
                            ) != 0,
                            showCorrectResult = cursor.getInt(
                                cursor.getColumnIndexOrThrow("show_correct_result"),
                            ) != 0,
                            cards = cardsBySet[id].orEmpty().map { it.second },
                            lastErrorCount = if (cursor.isNull(errorColumn)) {
                                null
                            } else {
                                cursor.getInt(errorColumn)
                            },
                        ),
                    )
                }
            }
        }
    }

    fun saveSet(
        setId: Long?,
        name: String,
        questionLanguage: LanguageOption,
        answerLanguage: LanguageOption,
        tolerancePercent: Int,
        ignoreCase: Boolean,
        stripNonAlphanumeric: Boolean,
        swapQuestionAndAnswer: Boolean,
        showCorrectResult: Boolean,
        cards: List<Pair<String, String>>,
    ) {
        val database = writableDatabase
        database.beginTransaction()
        try {
            val setValues = ContentValues().apply {
                put("name", name)
                put("question_language_tag", questionLanguage.languageTag)
                put("question_tts_engine", questionLanguage.enginePackage)
                put("answer_language_tag", answerLanguage.languageTag)
                put("answer_tts_engine", answerLanguage.enginePackage)
                put("tolerance_percent", tolerancePercent)
                put("ignore_case", ignoreCase)
                put("strip_non_alphanumeric", stripNonAlphanumeric)
                put("swap_question_answer", swapQuestionAndAnswer)
                put("show_correct_result", showCorrectResult)
            }
            val savedSetId = if (setId == null) {
                database.insertOrThrow("learning_set", null, setValues)
            } else {
                val updated = database.update(
                    "learning_set",
                    setValues,
                    "id = ?",
                    arrayOf(setId.toString()),
                )
                check(updated == 1) { "Learning set no longer exists" }
                database.delete("learning_card", "set_id = ?", arrayOf(setId.toString()))
                setId
            }
            cards.forEachIndexed { index, (question, answer) ->
                val cardValues = ContentValues().apply {
                    put("set_id", savedSetId)
                    put("position", index)
                    put("question", question)
                    put("answer", answer)
                }
                database.insertOrThrow("learning_card", null, cardValues)
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }

    fun saveLastErrorCount(setId: Long, errorCount: Int) {
        val values = ContentValues().apply { put("last_error_count", errorCount) }
        writableDatabase.update("learning_set", values, "id = ?", arrayOf(setId.toString()))
    }

    fun deleteSet(setId: Long) {
        writableDatabase.delete("learning_set", "id = ?", arrayOf(setId.toString()))
    }

    fun saveTimerMinutes(minutes: Int) {
        val values = ContentValues().apply {
            put("id", TIMER_ROW_ID)
            put("minutes", minutes)
        }
        writableDatabase.insertWithOnConflict(
            "timer_settings",
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    fun loadTimerMinutes(): Int? = readableDatabase.query(
        "timer_settings",
        arrayOf("minutes"),
        "id = ?",
        arrayOf(TIMER_ROW_ID.toString()),
        null,
        null,
        null,
    ).use { cursor ->
        if (cursor.moveToFirst()) cursor.getInt(0) else null
    }

    fun saveTimerCompletion(
        finishedAtMillis: Long,
        durationMinutes: Int,
        correctAnswers: Int,
        answerCount: Int,
    ) {
        val values = ContentValues().apply {
            put("finished_at", finishedAtMillis)
            put("duration_minutes", durationMinutes)
            put("correct_answers", correctAnswers)
            put("answer_count", answerCount)
        }
        writableDatabase.insertOrThrow("timer_history", null, values)
    }

    fun loadTimerHistory(): List<TimerHistoryEntry> = readableDatabase.query(
        "timer_history",
        arrayOf("id", "finished_at", "duration_minutes", "correct_answers", "answer_count"),
        null,
        null,
        null,
        null,
        "finished_at DESC, id DESC",
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(
                    TimerHistoryEntry(
                        id = cursor.getLong(0),
                        finishedAtMillis = cursor.getLong(1),
                        durationMinutes = cursor.getInt(2),
                        correctAnswers = cursor.getInt(3),
                        answerCount = cursor.getInt(4),
                    ),
                )
            }
        }
    }

    private fun loadAllCards(): List<Pair<Long, LearningCard>> = readableDatabase.query(
        "learning_card",
        arrayOf("id", "set_id", "question", "answer"),
        null,
        null,
        null,
        null,
        "set_id ASC, position ASC",
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(
                    cursor.getLong(1) to LearningCard(
                        id = cursor.getLong(0),
                        question = cursor.getString(2),
                        answer = cursor.getString(3),
                    ),
                )
            }
        }
    }

    private companion object {
        const val DATABASE_NAME = "card_learning.db"
        const val DATABASE_VERSION = 2
        const val TIMER_ROW_ID = 1
    }
}
