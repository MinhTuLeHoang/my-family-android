package com.minhtu.myfamily.tcb

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class TcbDbHelper(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "tcb_transactions.db"
        private const val DB_VERSION = 2

        private const val TABLE_TRANSACTIONS = "tcb_transactions"
        private const val COL_ID = "id"
        private const val COL_DIRECTION = "direction"
        private const val COL_AMOUNT = "amount"
        private const val COL_BALANCE_AFTER = "balance_after"
        private const val COL_ACCOUNT_HINT = "account_hint"
        private const val COL_CONTENT = "content"
        private const val COL_RAW_TEXT = "raw_text"
        private const val COL_OCCURRED_AT = "occurred_at_millis"
        private const val COL_SOURCE_PACKAGE = "source_package"

        private const val TABLE_WITHDRAWALS = "tcb_withdrawals"
        private const val COL_WITHDRAWAL_ID = "id"
        private const val COL_WITHDRAWAL_AMOUNT = "amount"
        private const val COL_WITHDRAWAL_NOTE = "note"
        private const val COL_WITHDRAWAL_CREATED_AT = "created_at_millis"
        private const val COL_WITHDRAWAL_ACCOUNT_HINT = "account_hint"

        @Volatile
        private var instance: TcbDbHelper? = null

        fun getInstance(context: Context): TcbDbHelper {
            return instance ?: synchronized(this) {
                instance ?: TcbDbHelper(context.applicationContext).also { instance = it }
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_TRANSACTIONS (
                $COL_ID TEXT PRIMARY KEY,
                $COL_DIRECTION TEXT NOT NULL,
                $COL_AMOUNT INTEGER NOT NULL,
                $COL_BALANCE_AFTER INTEGER,
                $COL_ACCOUNT_HINT TEXT NOT NULL DEFAULT '',
                $COL_CONTENT TEXT NOT NULL DEFAULT '',
                $COL_RAW_TEXT TEXT NOT NULL DEFAULT '',
                $COL_OCCURRED_AT INTEGER NOT NULL,
                $COL_SOURCE_PACKAGE TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_tcb_occurred_at ON $TABLE_TRANSACTIONS ($COL_OCCURRED_AT DESC)"
        )
        createWithdrawalsTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createWithdrawalsTable(db)
        }
    }

    private fun createWithdrawalsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_WITHDRAWALS (
                $COL_WITHDRAWAL_ID TEXT PRIMARY KEY,
                $COL_WITHDRAWAL_AMOUNT INTEGER NOT NULL,
                $COL_WITHDRAWAL_NOTE TEXT NOT NULL DEFAULT '',
                $COL_WITHDRAWAL_CREATED_AT INTEGER NOT NULL,
                $COL_WITHDRAWAL_ACCOUNT_HINT TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_tcb_withdrawals_created_at ON $TABLE_WITHDRAWALS ($COL_WITHDRAWAL_CREATED_AT DESC)"
        )
    }

    /**
     * Inserts the transaction if its dedup ID does not already exist.
     * Returns true when a new row was inserted.
     */
    fun insertIfNew(tx: TcbTransaction): Boolean {
        val values = ContentValues().apply {
            put(COL_ID, tx.id)
            put(COL_DIRECTION, tx.direction.name)
            put(COL_AMOUNT, tx.amount)
            if (tx.balanceAfter != null) put(COL_BALANCE_AFTER, tx.balanceAfter) else putNull(COL_BALANCE_AFTER)
            put(COL_ACCOUNT_HINT, tx.accountHint)
            put(COL_CONTENT, tx.content)
            put(COL_RAW_TEXT, tx.rawText)
            put(COL_OCCURRED_AT, tx.occurredAtMillis)
            put(COL_SOURCE_PACKAGE, tx.sourcePackage)
        }
        val rowId = writableDatabase.insertWithOnConflict(
            TABLE_TRANSACTIONS,
            null,
            values,
            SQLiteDatabase.CONFLICT_IGNORE
        )
        return rowId != -1L
    }

    fun getByRange(range: TcbDateRange): List<TcbTransaction> {
        val clauses = mutableListOf<String>()
        val args = mutableListOf<String>()
        if (range.fromMillis > 0L) {
            val op = if (range.fromExclusive) ">" else ">="
            clauses.add("$COL_OCCURRED_AT $op ?")
            args.add(range.fromMillis.toString())
        }
        if (range.toMillis > 0L) {
            clauses.add("$COL_OCCURRED_AT <= ?")
            args.add(range.toMillis.toString())
        }
        val selection = if (clauses.isNotEmpty()) clauses.joinToString(" AND ") else null
        val selectionArgs = if (args.isNotEmpty()) args.toTypedArray() else null

        val results = mutableListOf<TcbTransaction>()
        readableDatabase.query(
            TABLE_TRANSACTIONS,
            null,
            selection,
            selectionArgs,
            null,
            null,
            "$COL_OCCURRED_AT DESC"
        ).use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(COL_ID)
            val dirIdx = cursor.getColumnIndexOrThrow(COL_DIRECTION)
            val amountIdx = cursor.getColumnIndexOrThrow(COL_AMOUNT)
            val balanceIdx = cursor.getColumnIndexOrThrow(COL_BALANCE_AFTER)
            val accountIdx = cursor.getColumnIndexOrThrow(COL_ACCOUNT_HINT)
            val contentIdx = cursor.getColumnIndexOrThrow(COL_CONTENT)
            val rawIdx = cursor.getColumnIndexOrThrow(COL_RAW_TEXT)
            val timeIdx = cursor.getColumnIndexOrThrow(COL_OCCURRED_AT)
            val pkgIdx = cursor.getColumnIndexOrThrow(COL_SOURCE_PACKAGE)

            while (cursor.moveToNext()) {
                val direction = runCatching {
                    TcbDirection.valueOf(cursor.getString(dirIdx))
                }.getOrDefault(TcbDirection.OUT)
                results.add(
                    TcbTransaction(
                        id = cursor.getString(idIdx),
                        direction = direction,
                        amount = cursor.getLong(amountIdx),
                        balanceAfter = if (cursor.isNull(balanceIdx)) null else cursor.getLong(balanceIdx),
                        accountHint = cursor.getString(accountIdx),
                        content = cursor.getString(contentIdx),
                        rawText = cursor.getString(rawIdx),
                        occurredAtMillis = cursor.getLong(timeIdx),
                        sourcePackage = cursor.getString(pkgIdx)
                    )
                )
            }
        }
        return results
    }

    /**
     * Returns the most recent known balanceAfter per account strictly before the given range
     * (or at/before when range.fromExclusive is true) so balance gaps across checkpoints are detected.
     */
    fun getLatestBalancesBefore(range: TcbDateRange): Map<String, Long> {
        if (range.fromMillis <= 0L) return emptyMap()
        val op = if (range.fromExclusive) "<=" else "<"
        val balances = mutableMapOf<String, Long>()
        readableDatabase.query(
            TABLE_TRANSACTIONS,
            arrayOf(COL_ACCOUNT_HINT, COL_BALANCE_AFTER),
            "$COL_BALANCE_AFTER IS NOT NULL AND $COL_OCCURRED_AT $op ?",
            arrayOf(range.fromMillis.toString()),
            null,
            null,
            "$COL_OCCURRED_AT DESC"
        ).use { cursor ->
            val accountIdx = cursor.getColumnIndexOrThrow(COL_ACCOUNT_HINT)
            val balanceIdx = cursor.getColumnIndexOrThrow(COL_BALANCE_AFTER)
            while (cursor.moveToNext()) {
                val accountKey = cursor.getString(accountIdx).trim()
                if (accountKey !in balances && !cursor.isNull(balanceIdx)) {
                    balances[accountKey] = cursor.getLong(balanceIdx)
                }
            }
        }
        return balances
    }

    fun deleteById(id: String) {
        writableDatabase.delete(TABLE_TRANSACTIONS, "$COL_ID = ?", arrayOf(id))
    }

    fun deleteAll() {
        writableDatabase.delete(TABLE_TRANSACTIONS, null, null)
    }

    fun insertWithdrawal(withdrawal: TcbWithdrawal) {
        val values = ContentValues().apply {
            put(COL_WITHDRAWAL_ID, withdrawal.id)
            put(COL_WITHDRAWAL_AMOUNT, withdrawal.amount)
            put(COL_WITHDRAWAL_NOTE, withdrawal.note)
            put(COL_WITHDRAWAL_CREATED_AT, withdrawal.createdAtMillis)
            put(COL_WITHDRAWAL_ACCOUNT_HINT, withdrawal.accountHint)
        }
        writableDatabase.insertWithOnConflict(
            TABLE_WITHDRAWALS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun getWithdrawalsByRange(range: TcbDateRange): List<TcbWithdrawal> {
        val clauses = mutableListOf<String>()
        val args = mutableListOf<String>()
        if (range.fromMillis > 0L) {
            val op = if (range.fromExclusive) ">" else ">="
            clauses.add("$COL_WITHDRAWAL_CREATED_AT $op ?")
            args.add(range.fromMillis.toString())
        }
        if (range.toMillis > 0L) {
            clauses.add("$COL_WITHDRAWAL_CREATED_AT <= ?")
            args.add(range.toMillis.toString())
        }
        val selection = if (clauses.isNotEmpty()) clauses.joinToString(" AND ") else null
        val selectionArgs = if (args.isNotEmpty()) args.toTypedArray() else null

        val results = mutableListOf<TcbWithdrawal>()
        readableDatabase.query(
            TABLE_WITHDRAWALS,
            null,
            selection,
            selectionArgs,
            null,
            null,
            "$COL_WITHDRAWAL_CREATED_AT ASC"
        ).use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(COL_WITHDRAWAL_ID)
            val amountIdx = cursor.getColumnIndexOrThrow(COL_WITHDRAWAL_AMOUNT)
            val noteIdx = cursor.getColumnIndexOrThrow(COL_WITHDRAWAL_NOTE)
            val timeIdx = cursor.getColumnIndexOrThrow(COL_WITHDRAWAL_CREATED_AT)
            val accountIdx = cursor.getColumnIndexOrThrow(COL_WITHDRAWAL_ACCOUNT_HINT)
            while (cursor.moveToNext()) {
                results.add(
                    TcbWithdrawal(
                        id = cursor.getString(idIdx),
                        amount = cursor.getLong(amountIdx),
                        note = cursor.getString(noteIdx),
                        createdAtMillis = cursor.getLong(timeIdx),
                        accountHint = cursor.getString(accountIdx)
                    )
                )
            }
        }
        return results
    }

    fun deleteWithdrawalById(id: String) {
        writableDatabase.delete(TABLE_WITHDRAWALS, "$COL_WITHDRAWAL_ID = ?", arrayOf(id))
    }
}
