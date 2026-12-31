package com.minhtu.myfamily.calendar

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray

class CalendarEventDbHelper(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    companion object {
        const val DB_NAME = "calendar_events.db"
        private const val DB_VERSION = 1

        private const val TABLE_EVENTS = "calendar_events"
        private const val COL_ID = "id"
        private const val COL_TITLE = "title"
        private const val COL_NOTE = "note"
        private const val COL_CALENDAR_TYPE = "calendar_type"
        private const val COL_DAY = "day"
        private const val COL_MONTH = "month"
        private const val COL_YEAR = "year"
        private const val COL_IS_LEAP_MONTH = "is_leap_month"
        private const val COL_REPEAT_TYPE = "repeat_type"
        private const val COL_REMINDER_ENABLED = "reminder_enabled"
        private const val COL_REMINDER_DAYS_JSON = "reminder_days_json"
        private const val COL_REMINDER_HOUR = "reminder_hour"
        private const val COL_REMINDER_MINUTE = "reminder_minute"
        private const val COL_CREATED_AT = "created_at"
        private const val COL_UPDATED_AT = "updated_at"

        @Volatile
        private var instance: CalendarEventDbHelper? = null

        fun getInstance(context: Context): CalendarEventDbHelper {
            return instance ?: synchronized(this) {
                instance ?: CalendarEventDbHelper(context.applicationContext).also { instance = it }
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_EVENTS (
                $COL_ID TEXT PRIMARY KEY,
                $COL_TITLE TEXT NOT NULL,
                $COL_NOTE TEXT NOT NULL DEFAULT '',
                $COL_CALENDAR_TYPE TEXT NOT NULL,
                $COL_DAY INTEGER NOT NULL,
                $COL_MONTH INTEGER NOT NULL,
                $COL_YEAR INTEGER NOT NULL,
                $COL_IS_LEAP_MONTH INTEGER NOT NULL DEFAULT 0,
                $COL_REPEAT_TYPE TEXT NOT NULL,
                $COL_REMINDER_ENABLED INTEGER NOT NULL DEFAULT 1,
                $COL_REMINDER_DAYS_JSON TEXT NOT NULL,
                $COL_REMINDER_HOUR INTEGER NOT NULL DEFAULT 8,
                $COL_REMINDER_MINUTE INTEGER NOT NULL DEFAULT 0,
                $COL_CREATED_AT INTEGER NOT NULL,
                $COL_UPDATED_AT INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun getAllEvents(): List<CalendarEvent> {
        val result = ArrayList<CalendarEvent>()
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_EVENTS ORDER BY $COL_UPDATED_AT DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(readEvent(cursor))
            }
        }
        return result
    }

    fun getEventById(id: String): CalendarEvent? {
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_EVENTS WHERE $COL_ID = ? LIMIT 1",
            arrayOf(id)
        ).use { cursor ->
            return if (cursor.moveToFirst()) readEvent(cursor) else null
        }
    }

    fun upsertEvent(event: CalendarEvent) {
        val values = ContentValues().apply {
            put(COL_ID, event.id)
            put(COL_TITLE, event.title.trim())
            put(COL_NOTE, event.note.trim())
            put(COL_CALENDAR_TYPE, event.calendarType.name)
            put(COL_DAY, event.day)
            put(COL_MONTH, event.month)
            put(COL_YEAR, event.year)
            put(COL_IS_LEAP_MONTH, if (event.isLeapMonth) 1 else 0)
            put(COL_REPEAT_TYPE, event.repeatType.name)
            put(COL_REMINDER_ENABLED, if (event.reminderEnabled) 1 else 0)
            put(COL_REMINDER_DAYS_JSON, encodeDays(event.reminderDaysBefore))
            put(COL_REMINDER_HOUR, event.reminderHour)
            put(COL_REMINDER_MINUTE, event.reminderMinute)
            put(COL_CREATED_AT, event.createdAt)
            put(COL_UPDATED_AT, System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict(
            TABLE_EVENTS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun deleteEvent(id: String): Int {
        return writableDatabase.delete(TABLE_EVENTS, "$COL_ID = ?", arrayOf(id))
    }

    fun deleteAll(): Int {
        return writableDatabase.delete(TABLE_EVENTS, null, null)
    }

    private fun readEvent(cursor: Cursor): CalendarEvent {
        return CalendarEvent(
            id = cursor.getString(cursor.getColumnIndexOrThrow(COL_ID)),
            title = cursor.getString(cursor.getColumnIndexOrThrow(COL_TITLE)),
            note = cursor.getString(cursor.getColumnIndexOrThrow(COL_NOTE)),
            calendarType = CalendarType.fromName(
                cursor.getString(cursor.getColumnIndexOrThrow(COL_CALENDAR_TYPE))
            ),
            day = cursor.getInt(cursor.getColumnIndexOrThrow(COL_DAY)),
            month = cursor.getInt(cursor.getColumnIndexOrThrow(COL_MONTH)),
            year = cursor.getInt(cursor.getColumnIndexOrThrow(COL_YEAR)),
            isLeapMonth = cursor.getInt(cursor.getColumnIndexOrThrow(COL_IS_LEAP_MONTH)) == 1,
            repeatType = RepeatType.fromName(
                cursor.getString(cursor.getColumnIndexOrThrow(COL_REPEAT_TYPE))
            ),
            reminderEnabled = cursor.getInt(cursor.getColumnIndexOrThrow(COL_REMINDER_ENABLED)) == 1,
            reminderDaysBefore = decodeDays(
                cursor.getString(cursor.getColumnIndexOrThrow(COL_REMINDER_DAYS_JSON))
            ),
            reminderHour = cursor.getInt(cursor.getColumnIndexOrThrow(COL_REMINDER_HOUR)),
            reminderMinute = cursor.getInt(cursor.getColumnIndexOrThrow(COL_REMINDER_MINUTE)),
            createdAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_CREATED_AT)),
            updatedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_UPDATED_AT))
        )
    }

    private fun encodeDays(days: List<Int>): String {
        val arr = JSONArray()
        CalendarEvent.sortReminderRules(days).forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeDays(json: String?): List<Int> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val value = arr.optInt(i, Int.MIN_VALUE)
                    if (CalendarEvent.isValidReminderRule(value)) add(value)
                }
            }.let { CalendarEvent.sortReminderRules(it) }
        }.getOrDefault(emptyList())
    }
}
