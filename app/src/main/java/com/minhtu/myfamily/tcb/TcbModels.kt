package com.minhtu.myfamily.tcb

enum class TcbDirection {
    IN,
    OUT
}

enum class TcbFilterPeriod {
    TODAY,
    THIS_MONTH,
    ALL
}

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

data class TcbPeriodSummary(
    val totalIn: Long,
    val totalOut: Long,
    val net: Long,
    val countIn: Int,
    val countOut: Int,
    val latestBalance: Long?
)
