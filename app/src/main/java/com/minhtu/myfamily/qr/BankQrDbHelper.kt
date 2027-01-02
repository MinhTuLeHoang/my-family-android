package com.minhtu.myfamily.qr

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class BankQrDbHelper(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "bank_qr_wallet.db"
        private const val DB_VERSION = 1

        private const val TABLE_QRS = "bank_qrs"
        private const val COL_ID = "id"
        private const val COL_BANK_BIN = "bank_bin"
        private const val COL_BANK_NAME = "bank_name"
        private const val COL_BANK_CODE = "bank_code"
        private const val COL_BRAND_COLOR = "brand_color_hex"
        private const val COL_ACCOUNT_NUMBER = "account_number"
        private const val COL_ACCOUNT_NAME = "account_name"
        private const val COL_LABEL = "label"
        private const val COL_PAYLOAD = "payload"
        private const val COL_IS_DEFAULT = "is_default"
        private const val COL_SORT_ORDER = "sort_order"
        private const val COL_CREATED_AT = "created_at_millis"

        @Volatile
        private var instance: BankQrDbHelper? = null

        fun getInstance(context: Context): BankQrDbHelper {
            return instance ?: synchronized(this) {
                instance ?: BankQrDbHelper(context.applicationContext).also { instance = it }
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_QRS (
                $COL_ID TEXT PRIMARY KEY,
                $COL_BANK_BIN TEXT NOT NULL DEFAULT '',
                $COL_BANK_NAME TEXT NOT NULL DEFAULT '',
                $COL_BANK_CODE TEXT NOT NULL DEFAULT 'QR',
                $COL_BRAND_COLOR TEXT NOT NULL DEFAULT '#485E82',
                $COL_ACCOUNT_NUMBER TEXT NOT NULL DEFAULT '',
                $COL_ACCOUNT_NAME TEXT NOT NULL DEFAULT '',
                $COL_LABEL TEXT NOT NULL DEFAULT '',
                $COL_PAYLOAD TEXT NOT NULL,
                $COL_IS_DEFAULT INTEGER NOT NULL DEFAULT 0,
                $COL_SORT_ORDER INTEGER NOT NULL DEFAULT 0,
                $COL_CREATED_AT INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun getAll(): List<BankQrItem> {
        return getAllInternal(readableDatabase)
    }

    private fun getAllInternal(db: SQLiteDatabase): List<BankQrItem> {
        val list = mutableListOf<BankQrItem>()
        db.query(
            TABLE_QRS,
            null,
            null,
            null,
            null,
            null,
            "$COL_SORT_ORDER ASC, $COL_CREATED_AT ASC"
        ).use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(COL_ID)
            val binIdx = cursor.getColumnIndexOrThrow(COL_BANK_BIN)
            val nameIdx = cursor.getColumnIndexOrThrow(COL_BANK_NAME)
            val codeIdx = cursor.getColumnIndexOrThrow(COL_BANK_CODE)
            val colorIdx = cursor.getColumnIndexOrThrow(COL_BRAND_COLOR)
            val accNumIdx = cursor.getColumnIndexOrThrow(COL_ACCOUNT_NUMBER)
            val accNameIdx = cursor.getColumnIndexOrThrow(COL_ACCOUNT_NAME)
            val labelIdx = cursor.getColumnIndexOrThrow(COL_LABEL)
            val payloadIdx = cursor.getColumnIndexOrThrow(COL_PAYLOAD)
            val defaultIdx = cursor.getColumnIndexOrThrow(COL_IS_DEFAULT)
            val sortIdx = cursor.getColumnIndexOrThrow(COL_SORT_ORDER)
            val createdIdx = cursor.getColumnIndexOrThrow(COL_CREATED_AT)
            while (cursor.moveToNext()) {
                list.add(
                    BankQrItem(
                        id = cursor.getString(idIdx),
                        bankBin = cursor.getString(binIdx),
                        bankName = cursor.getString(nameIdx),
                        bankCode = cursor.getString(codeIdx),
                        brandColorHex = cursor.getString(colorIdx),
                        accountNumber = cursor.getString(accNumIdx),
                        accountName = cursor.getString(accNameIdx),
                        label = cursor.getString(labelIdx),
                        payload = cursor.getString(payloadIdx),
                        isDefault = cursor.getInt(defaultIdx) == 1,
                        sortOrder = cursor.getInt(sortIdx),
                        createdAtMillis = cursor.getLong(createdIdx)
                    )
                )
            }
        }
        return list
    }

    fun getById(id: String): BankQrItem? {
        return getAll().firstOrNull { it.id == id }
    }

    fun upsert(item: BankQrItem) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val allBefore = getAllInternal(db)
            val existingRow = allBefore.firstOrNull { it.id == item.id }
            val isFirstEver = allBefore.isEmpty()
            val hasOtherDefault = allBefore.any { it.id != item.id && it.isDefault }

            // Preserve user's unchecked choice when another default already exists;
            // only force default if the DB is empty or no default would remain.
            val shouldBeDefault = when {
                isFirstEver -> true
                item.isDefault -> true
                !hasOtherDefault && existingRow != null -> true
                !hasOtherDefault -> true
                else -> false
            }

            if (shouldBeDefault) {
                val clearValues = ContentValues().apply { put(COL_IS_DEFAULT, 0) }
                db.update(TABLE_QRS, clearValues, null, null)
            }

            val sortOrder = existingRow?.sortOrder ?: (allBefore.maxOfOrNull { it.sortOrder }?.plus(1) ?: 0)
            val values = ContentValues().apply {
                put(COL_ID, item.id)
                put(COL_BANK_BIN, item.bankBin)
                put(COL_BANK_NAME, item.bankName)
                put(COL_BANK_CODE, item.bankCode)
                put(COL_BRAND_COLOR, item.brandColorHex)
                put(COL_ACCOUNT_NUMBER, item.accountNumber)
                put(COL_ACCOUNT_NAME, item.accountName)
                put(COL_LABEL, item.label)
                put(COL_PAYLOAD, item.payload)
                put(COL_IS_DEFAULT, if (shouldBeDefault) 1 else 0)
                put(COL_SORT_ORDER, sortOrder)
                put(COL_CREATED_AT, item.createdAtMillis)
            }
            db.insertWithOnConflict(TABLE_QRS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
            ensureSingleDefault(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun setDefault(id: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val clearValues = ContentValues().apply { put(COL_IS_DEFAULT, 0) }
            db.update(TABLE_QRS, clearValues, null, null)
            val setValues = ContentValues().apply { put(COL_IS_DEFAULT, 1) }
            db.update(TABLE_QRS, setValues, "$COL_ID = ?", arrayOf(id))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun moveItem(id: String, moveUp: Boolean): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val items = getAllInternal(db).toMutableList()
            val index = items.indexOfFirst { it.id == id }
            if (index < 0) return false
            val targetIndex = if (moveUp) index - 1 else index + 1
            if (targetIndex < 0 || targetIndex >= items.size) return false

            val moved = items.removeAt(index)
            items.add(targetIndex, moved)

            items.forEachIndexed { idx, row ->
                val values = ContentValues().apply { put(COL_SORT_ORDER, idx) }
                db.update(TABLE_QRS, values, "$COL_ID = ?", arrayOf(row.id))
            }
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    fun saveOrder(orderedIds: List<String>) {
        if (orderedIds.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            orderedIds.forEachIndexed { idx, id ->
                val values = ContentValues().apply { put(COL_SORT_ORDER, idx) }
                db.update(TABLE_QRS, values, "$COL_ID = ?", arrayOf(id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun deleteById(id: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_QRS, "$COL_ID = ?", arrayOf(id))
            ensureSingleDefault(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun ensureSingleDefault(db: SQLiteDatabase) {
        val rows = getAllInternal(db)
        if (rows.isEmpty()) return
        val defaults = rows.filter { it.isDefault }
        if (defaults.size == 1) return

        val keepId = defaults.firstOrNull()?.id ?: rows.first().id
        val clearValues = ContentValues().apply { put(COL_IS_DEFAULT, 0) }
        db.update(TABLE_QRS, clearValues, null, null)
        val setValues = ContentValues().apply { put(COL_IS_DEFAULT, 1) }
        db.update(TABLE_QRS, setValues, "$COL_ID = ?", arrayOf(keepId))
    }
}
