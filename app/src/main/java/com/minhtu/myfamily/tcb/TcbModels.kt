package com.minhtu.myfamily.tcb

enum class TcbDirection {
    IN,
    OUT
}

enum class TcbFilterPeriod {
    CUSTOM,
    DAY,
    MONTH,
    YEAR
}

data class TcbDateRange(
    val fromMillis: Long,
    val toMillis: Long,
    val fromExclusive: Boolean = false
)

data class TcbTransaction(
    val id: String,
    val direction: TcbDirection,
    val amount: Long,
    val balanceAfter: Long?,
    val accountHint: String,
    val content: String,
    val rawText: String,
    val occurredAtMillis: Long,
    val sourcePackage: String
)

data class TcbWithdrawal(
    val id: String,
    val amount: Long,
    val note: String = "",
    val createdAtMillis: Long,
    val accountHint: String = ""
)

data class TcbPeriodSummary(
    val totalIn: Long,
    val totalOut: Long,
    val net: Long,
    val countIn: Int,
    val countOut: Int,
    val latestBalance: Long?,
    val inferredInCount: Int = 0,
    val inferredOutCount: Int = 0,
    val inferredInTotal: Long = 0L,
    val inferredOutTotal: Long = 0L,
    val withdrawalMatchedTotal: Long = 0L,
    val withdrawalPendingTotal: Long = 0L,
    val withdrawalCount: Int = 0
)
