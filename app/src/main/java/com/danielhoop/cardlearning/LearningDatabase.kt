package com.danielhoop.cardlearning

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class LearningDatabase(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(database: SQLiteDatabase) {
        createLearningGroupTable(database)
        database.execSQL(
            """
            CREATE TABLE learning_set (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                group_id INTEGER NOT NULL,
                name TEXT NOT NULL COLLATE NOCASE,
                question_language_tag TEXT NOT NULL,
                question_tts_engine TEXT NOT NULL,
                answer_language_tag TEXT NOT NULL,
                answer_tts_engine TEXT NOT NULL,
                tolerance_percent INTEGER NOT NULL,
                ignore_case INTEGER NOT NULL,
                strip_non_alphanumeric INTEGER NOT NULL DEFAULT 1,
                swap_question_answer INTEGER NOT NULL DEFAULT 0,
                last_error_count INTEGER,
                FOREIGN KEY(group_id) REFERENCES learning_group(id) ON DELETE CASCADE,
                UNIQUE(group_id, name)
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
        createPracticeSettingsTable(database)
    }

    override fun onConfigure(database: SQLiteDatabase) {
        super.onConfigure(database)
        database.setForeignKeyConstraintsEnabled(true)
    }

    override fun onUpgrade(database: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2 && !hasColumn(database, "learning_set", "show_correct_result")) {
            database.execSQL(
                "ALTER TABLE learning_set ADD COLUMN show_correct_result INTEGER NOT NULL DEFAULT 0",
            )
        }
        if (oldVersion < 3) createPracticeSettingsTable(database)
        if (oldVersion < 4) {
            if (oldVersion >= 3 && !hasColumn(database, "practice_settings", "show_correct_result")) {
                database.execSQL(
                    "ALTER TABLE practice_settings ADD COLUMN show_correct_result INTEGER NOT NULL DEFAULT 0",
                )
            }
            migrateShowCorrectResultToPracticeSettings(database)
            removeShowCorrectResultFromLearningSets(database)
        }
        if (oldVersion < 5) {
            addColumnIfMissing(database, "practice_settings", "default_question_language_tag", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(database, "practice_settings", "default_question_tts_engine", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(database, "practice_settings", "default_answer_language_tag", "TEXT NOT NULL DEFAULT ''")
            addColumnIfMissing(database, "practice_settings", "default_answer_tts_engine", "TEXT NOT NULL DEFAULT ''")
        }
        if (oldVersion < 6) migrateSetsToGroups(database)
        if (oldVersion < 7) migrateSetNamesToGroups(database)
        if (oldVersion < 8) addColumnIfMissing(
            database,
            "practice_settings",
            "qr_page_byte_limit",
            "INTEGER NOT NULL DEFAULT $DEFAULT_QR_PAGE_BYTE_LIMIT",
        )
    }

    fun loadGroups(): List<LearningGroup> = readableDatabase.query(
        "learning_group",
        arrayOf("id", "name"),
        null,
        null,
        null,
        null,
        "name COLLATE NOCASE ASC",
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(LearningGroup(cursor.getLong(0), cursor.getString(1)))
            }
        }
    }

    fun createGroup(name: String): Long = writableDatabase.insertOrThrow(
        "learning_group",
        null,
        ContentValues().apply { put("name", name) },
    )

    fun importGroup(name: String, sets: List<LearningSet>): Long {
        val database = writableDatabase
        database.beginTransaction()
        try {
            fun uniqueName(table: String, requested: String, groupId: Long? = null): String {
                val base = requested.trim().ifEmpty { "Imported" }
                var candidate = base
                var suffix = 2
                while (database.query(
                        table,
                        arrayOf("id"),
                        if (groupId == null) "name = ? COLLATE NOCASE" else "name = ? COLLATE NOCASE AND group_id = ?",
                        if (groupId == null) arrayOf(candidate) else arrayOf(candidate, groupId.toString()),
                        null,
                        null,
                        null,
                        "1",
                    ).use { it.moveToFirst() }
                ) {
                    candidate = "$base ($suffix)"
                    suffix++
                }
                return candidate
            }

            val groupId = database.insertOrThrow(
                "learning_group",
                null,
                ContentValues().apply { put("name", uniqueName("learning_group", name)) },
            )
            sets.forEach { set ->
                val values = ContentValues().apply {
                    put("group_id", groupId)
                    put("name", uniqueName("learning_set", set.name, groupId))
                    put("question_language_tag", set.questionLanguageTag)
                    put("question_tts_engine", set.questionTtsEngine)
                    put("answer_language_tag", set.answerLanguageTag)
                    put("answer_tts_engine", set.answerTtsEngine)
                    put("tolerance_percent", set.tolerancePercent)
                    put("ignore_case", set.ignoreCase)
                    put("strip_non_alphanumeric", set.stripNonAlphanumeric)
                    put("swap_question_answer", set.swapQuestionAndAnswer)
                }
                val setId = database.insertOrThrow("learning_set", null, values)
                set.cards.forEachIndexed { index, card ->
                    database.insertOrThrow(
                        "learning_card",
                        null,
                        ContentValues().apply {
                            put("set_id", setId)
                            put("position", index)
                            put("question", card.question)
                            put("answer", card.answer)
                        },
                    )
                }
            }
            database.setTransactionSuccessful()
            return groupId
        } finally {
            database.endTransaction()
        }
    }

    fun updateGroup(groupId: Long, name: String) {
        val updated = writableDatabase.update(
            "learning_group",
            ContentValues().apply { put("name", name) },
            "id = ?",
            arrayOf(groupId.toString()),
        )
        check(updated == 1) { "Learning group no longer exists" }
    }

    fun deleteGroup(groupId: Long) {
        writableDatabase.delete("learning_group", "id = ?", arrayOf(groupId.toString()))
    }

    fun loadSets(groupId: Long): List<LearningSet> {
        val cardsBySet = loadAllCards().groupBy { it.first }
        return readableDatabase.query(
            "learning_set",
            arrayOf(
                "id", "name", "question_language_tag", "question_tts_engine",
                "answer_language_tag", "answer_tts_engine", "tolerance_percent",
                "ignore_case", "strip_non_alphanumeric", "swap_question_answer",
                "last_error_count",
            ),
            "group_id = ?",
            arrayOf(groupId.toString()),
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
        groupId: Long,
        name: String,
        questionLanguage: LanguageOption,
        answerLanguage: LanguageOption,
        tolerancePercent: Int,
        ignoreCase: Boolean,
        stripNonAlphanumeric: Boolean,
        swapQuestionAndAnswer: Boolean,
        cards: List<Pair<String, String>>,
    ) {
        val database = writableDatabase
        database.beginTransaction()
        try {
            val setValues = ContentValues().apply {
                put("group_id", groupId)
                put("name", name)
                put("question_language_tag", questionLanguage.languageTag)
                put("question_tts_engine", questionLanguage.enginePackage)
                put("answer_language_tag", answerLanguage.languageTag)
                put("answer_tts_engine", answerLanguage.enginePackage)
                put("tolerance_percent", tolerancePercent)
                put("ignore_case", ignoreCase)
                put("strip_non_alphanumeric", stripNonAlphanumeric)
                put("swap_question_answer", swapQuestionAndAnswer)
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

    fun savePracticeSettings(settings: PracticeSettings) {
        require(settings.repeatMistakesCount in MIN_REPEAT_MISTAKES_COUNT..MAX_REPEAT_MISTAKES_COUNT)
        val values = ContentValues().apply {
            put("id", PRACTICE_SETTINGS_ROW_ID)
            put("show_correct_result", settings.showCorrectResult)
            put("repeat_set_when_no_mistakes", settings.repeatSetWhenNoMistakes)
            put("repeat_mistakes_count", settings.repeatMistakesCount)
            put("default_question_language_tag", settings.defaultQuestionLanguageTag)
            put("default_question_tts_engine", settings.defaultQuestionTtsEngine)
            put("default_answer_language_tag", settings.defaultAnswerLanguageTag)
            put("default_answer_tts_engine", settings.defaultAnswerTtsEngine)
        }
        val database = writableDatabase
        val updated = database.update(
            "practice_settings",
            values,
            "id = ?",
            arrayOf(PRACTICE_SETTINGS_ROW_ID.toString()),
        )
        if (updated == 0) database.insertOrThrow("practice_settings", null, values)
    }

    fun loadQrPageByteLimit(): Int = readableDatabase.query(
        "practice_settings",
        arrayOf("qr_page_byte_limit"),
        "id = ?",
        arrayOf(PRACTICE_SETTINGS_ROW_ID.toString()),
        null,
        null,
        null,
    ).use { cursor ->
        if (cursor.moveToFirst()) {
            cursor.getInt(0).coerceIn(1, MAX_QR_PAGE_BYTE_LIMIT)
        } else {
            DEFAULT_QR_PAGE_BYTE_LIMIT
        }
    }

    fun saveQrPageByteLimit(value: Int) {
        require(value in 1..MAX_QR_PAGE_BYTE_LIMIT)
        val database = writableDatabase
        val updated = database.update(
            "practice_settings",
            ContentValues().apply { put("qr_page_byte_limit", value) },
            "id = ?",
            arrayOf(PRACTICE_SETTINGS_ROW_ID.toString()),
        )
        if (updated == 0) {
            database.insertOrThrow(
                "practice_settings",
                null,
                ContentValues().apply {
                    put("id", PRACTICE_SETTINGS_ROW_ID)
                    put("qr_page_byte_limit", value)
                },
            )
        }
    }

    fun loadPracticeSettings(): PracticeSettings = readableDatabase.query(
        "practice_settings",
        arrayOf(
            "show_correct_result", "repeat_set_when_no_mistakes", "repeat_mistakes_count",
            "default_question_language_tag", "default_question_tts_engine",
            "default_answer_language_tag", "default_answer_tts_engine",
        ),
        "id = ?",
        arrayOf(PRACTICE_SETTINGS_ROW_ID.toString()),
        null,
        null,
        null,
    ).use { cursor ->
        if (!cursor.moveToFirst()) {
            PracticeSettings(
                showCorrectResult = false,
                repeatSetWhenNoMistakes = false,
                repeatMistakesCount = DEFAULT_REPEAT_MISTAKES_COUNT,
                defaultQuestionLanguageTag = "",
                defaultQuestionTtsEngine = "",
                defaultAnswerLanguageTag = "",
                defaultAnswerTtsEngine = "",
            )
        } else {
            PracticeSettings(
                showCorrectResult = cursor.getInt(0) != 0,
                repeatSetWhenNoMistakes = cursor.getInt(1) != 0,
                repeatMistakesCount = cursor.getInt(2).coerceIn(
                    MIN_REPEAT_MISTAKES_COUNT,
                    MAX_REPEAT_MISTAKES_COUNT,
                ),
                defaultQuestionLanguageTag = cursor.getString(3),
                defaultQuestionTtsEngine = cursor.getString(4),
                defaultAnswerLanguageTag = cursor.getString(5),
                defaultAnswerTtsEngine = cursor.getString(6),
            )
        }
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

    private fun createPracticeSettingsTable(database: SQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS practice_settings (
                id INTEGER PRIMARY KEY,
                show_correct_result INTEGER NOT NULL DEFAULT 0,
                repeat_set_when_no_mistakes INTEGER NOT NULL DEFAULT 0,
                repeat_mistakes_count INTEGER NOT NULL DEFAULT $DEFAULT_REPEAT_MISTAKES_COUNT,
                default_question_language_tag TEXT NOT NULL DEFAULT '',
                default_question_tts_engine TEXT NOT NULL DEFAULT '',
                default_answer_language_tag TEXT NOT NULL DEFAULT '',
                default_answer_tts_engine TEXT NOT NULL DEFAULT '',
                qr_page_byte_limit INTEGER NOT NULL DEFAULT $DEFAULT_QR_PAGE_BYTE_LIMIT
            )
            """.trimIndent(),
        )
    }

    private fun createLearningGroupTable(database: SQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS learning_group (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL COLLATE NOCASE UNIQUE
            )
            """.trimIndent(),
        )
    }

    private fun hasColumn(database: SQLiteDatabase, table: String, column: String): Boolean =
        database.rawQuery("PRAGMA table_info($table)", null).use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow("name")
            var found = false
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIndex) == column) found = true
            }
            found
        }

    private fun addColumnIfMissing(
        database: SQLiteDatabase,
        table: String,
        column: String,
        definition: String,
    ) {
        if (!hasColumn(database, table, column)) {
            database.execSQL("ALTER TABLE $table ADD COLUMN $column $definition")
        }
    }

    private fun migrateSetsToGroups(database: SQLiteDatabase) {
        createLearningGroupTable(database)
        database.execSQL(
            """
            INSERT OR IGNORE INTO learning_group (id, name)
            SELECT 1, 'Group 1' FROM learning_set LIMIT 1
            """.trimIndent(),
        )
        database.execSQL("ALTER TABLE learning_card RENAME TO learning_card_before_v6")
        database.execSQL("ALTER TABLE learning_set RENAME TO learning_set_before_v6")
        database.execSQL(
            """
            CREATE TABLE learning_set (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                group_id INTEGER NOT NULL,
                name TEXT NOT NULL COLLATE NOCASE UNIQUE,
                question_language_tag TEXT NOT NULL,
                question_tts_engine TEXT NOT NULL,
                answer_language_tag TEXT NOT NULL,
                answer_tts_engine TEXT NOT NULL,
                tolerance_percent INTEGER NOT NULL,
                ignore_case INTEGER NOT NULL,
                strip_non_alphanumeric INTEGER NOT NULL DEFAULT 1,
                swap_question_answer INTEGER NOT NULL DEFAULT 0,
                last_error_count INTEGER,
                FOREIGN KEY(group_id) REFERENCES learning_group(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        database.execSQL(
            """
            INSERT INTO learning_set (
                id, group_id, name, question_language_tag, question_tts_engine,
                answer_language_tag, answer_tts_engine, tolerance_percent, ignore_case,
                strip_non_alphanumeric, swap_question_answer, last_error_count
            )
            SELECT
                id, 1, name, question_language_tag, question_tts_engine,
                answer_language_tag, answer_tts_engine, tolerance_percent, ignore_case,
                strip_non_alphanumeric, swap_question_answer, last_error_count
            FROM learning_set_before_v6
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
            INSERT INTO learning_card (id, set_id, position, question, answer)
            SELECT id, set_id, position, question, answer FROM learning_card_before_v6
            """.trimIndent(),
        )
        database.execSQL("DROP TABLE learning_card_before_v6")
        database.execSQL("DROP TABLE learning_set_before_v6")
    }

    private fun migrateSetNamesToGroups(database: SQLiteDatabase) {
        database.execSQL("ALTER TABLE learning_card RENAME TO learning_card_before_v7")
        database.execSQL("ALTER TABLE learning_set RENAME TO learning_set_before_v7")
        database.execSQL(
            """
            CREATE TABLE learning_set (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                group_id INTEGER NOT NULL,
                name TEXT NOT NULL COLLATE NOCASE,
                question_language_tag TEXT NOT NULL,
                question_tts_engine TEXT NOT NULL,
                answer_language_tag TEXT NOT NULL,
                answer_tts_engine TEXT NOT NULL,
                tolerance_percent INTEGER NOT NULL,
                ignore_case INTEGER NOT NULL,
                strip_non_alphanumeric INTEGER NOT NULL DEFAULT 1,
                swap_question_answer INTEGER NOT NULL DEFAULT 0,
                last_error_count INTEGER,
                FOREIGN KEY(group_id) REFERENCES learning_group(id) ON DELETE CASCADE,
                UNIQUE(group_id, name)
            )
            """.trimIndent(),
        )
        database.execSQL(
            """
            INSERT INTO learning_set (
                id, group_id, name, question_language_tag, question_tts_engine,
                answer_language_tag, answer_tts_engine, tolerance_percent, ignore_case,
                strip_non_alphanumeric, swap_question_answer, last_error_count
            )
            SELECT id, group_id, name, question_language_tag, question_tts_engine,
                answer_language_tag, answer_tts_engine, tolerance_percent, ignore_case,
                strip_non_alphanumeric, swap_question_answer, last_error_count
            FROM learning_set_before_v7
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
            INSERT INTO learning_card (id, set_id, position, question, answer)
            SELECT id, set_id, position, question, answer FROM learning_card_before_v7
            """.trimIndent(),
        )
        database.execSQL("DROP TABLE learning_card_before_v7")
        database.execSQL("DROP TABLE learning_set_before_v7")
    }

    private fun removeShowCorrectResultFromLearningSets(database: SQLiteDatabase) {
        database.execSQL("ALTER TABLE learning_card RENAME TO learning_card_before_v4")
        database.execSQL("ALTER TABLE learning_set RENAME TO learning_set_before_v4")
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
                last_error_count INTEGER
            )
            """.trimIndent(),
        )
        database.execSQL(
            """
            INSERT INTO learning_set (
                id, name, question_language_tag, question_tts_engine,
                answer_language_tag, answer_tts_engine, tolerance_percent, ignore_case,
                strip_non_alphanumeric, swap_question_answer, last_error_count
            )
            SELECT
                id, name, question_language_tag, question_tts_engine,
                answer_language_tag, answer_tts_engine, tolerance_percent, ignore_case,
                strip_non_alphanumeric, swap_question_answer, last_error_count
            FROM learning_set_before_v4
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
            INSERT INTO learning_card (id, set_id, position, question, answer)
            SELECT id, set_id, position, question, answer FROM learning_card_before_v4
            """.trimIndent(),
        )
        database.execSQL("DROP TABLE learning_card_before_v4")
        database.execSQL("DROP TABLE learning_set_before_v4")
    }

    private fun migrateShowCorrectResultToPracticeSettings(database: SQLiteDatabase) {
        val enabledInAnySet = database.rawQuery(
            "SELECT EXISTS(SELECT 1 FROM learning_set WHERE show_correct_result != 0)",
            null,
        ).use { cursor ->
            cursor.moveToFirst() && cursor.getInt(0) != 0
        }
        database.execSQL(
            """
            INSERT OR IGNORE INTO practice_settings (
                id, show_correct_result, repeat_set_when_no_mistakes, repeat_mistakes_count
            ) VALUES ($PRACTICE_SETTINGS_ROW_ID, 0, 0, $DEFAULT_REPEAT_MISTAKES_COUNT)
            """.trimIndent(),
        )
        if (enabledInAnySet) {
            database.execSQL(
                "UPDATE practice_settings SET show_correct_result = 1 WHERE id = $PRACTICE_SETTINGS_ROW_ID",
            )
        }
    }

    private companion object {
        const val DATABASE_NAME = "card_learning.db"
        const val DATABASE_VERSION = 8
        const val TIMER_ROW_ID = 1
        const val PRACTICE_SETTINGS_ROW_ID = 1
    }
}
