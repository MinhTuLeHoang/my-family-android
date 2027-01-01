package com.minhtu.myfamily.tcb

import java.security.MessageDigest
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure-Kotlin parser for Techcombank (TCB) balance-change notifications.
 * Kept free of Android framework dependencies so it can be unit-tested on the JVM.
 */
object TcbNotificationParser {

    private val SIGNED_AMOUNT_REGEX = Regex(
        """(?<![A-Za-z0-9])([+-])\s*((?:VND|VNĐ|đ|₫)\s*)?([\d.,]+)(\s*(?:VND|VNĐ|đ|₫))?""",
        RegexOption.IGNORE_CASE
    )
    private val BALANCE_REGEX = Regex(
        """\b(?:SD|Số dư|So du)[:\s]*(?:(?:VND|VNĐ|đ|₫)\s*)?([\d.,]+)(?:\s*(?:VND|VNĐ|đ|₫))?""",
        RegexOption.IGNORE_CASE
    )
    private val ACCOUNT_REGEX = Regex(
        """\b(?:TK|Tài khoản|Tai khoan)[:\s]*([0-9*xX]+)""",
        RegexOption.IGNORE_CASE
    )
    private val CONTENT_REGEX = Regex(
        """\b(?:ND|Nội dung|Noi dung)[:\s]+(.+)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val IGNORED_KEYWORDS = listOf(
        "otp",
        "mã xác thực",
        "ma xac thuc",
        "khuyến mãi",
        "khuyen mai",
        "ưu đãi",
        "uu dai",
        "hoàn tiền lên đến",
        "hoan tien len den"
    )

    fun matchesTargetPackage(notificationPackage: String?, selectedPackage: String?): Boolean {
        if (notificationPackage.isNullOrBlank() || selectedPackage.isNullOrBlank()) return false
        return notificationPackage.trim() == selectedPackage.trim()
    }

    fun parse(
        title: String?,
        text: String?,
        bigText: String? = null,
        occurredAtMillis: Long = System.currentTimeMillis(),
        sourcePackage: String = "vn.com.techcombank.bb.app"
    ): TcbTransaction? {
        val primaryBody = listOfNotNull(bigText, text)
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()
        val combined = listOfNotNull(title?.trim()?.takeIf { it.isNotEmpty() }, primaryBody.takeIf { it.isNotEmpty() })
            .joinToString("\n")
            .trim()
        if (combined.isEmpty()) return null

        val lowered = combined.lowercase(Locale.ROOT)
        // Skip OTP / promotional messages unless there is an explicit balance-change signature
        val hasBalanceWord = lowered.contains("sd:") ||
            lowered.contains("số dư") ||
            lowered.contains("so du") ||
            lowered.contains("gd:") ||
            lowered.contains("biến động") ||
            lowered.contains("bien dong")
        if (IGNORED_KEYWORDS.any { lowered.contains(it) } && !hasBalanceWord) {
            return null
        }

        val validAmountMatches = SIGNED_AMOUNT_REGEX.findAll(combined)
            .filter { match -> parseAmount(match.groupValues[3]) > 0L }
            .toList()
        val amountMatch = validAmountMatches
            .firstOrNull { match -> match.groupValues[2].isNotBlank() || match.groupValues[4].isNotBlank() }
            ?: validAmountMatches.firstOrNull()
            ?: return null

        val direction = if (amountMatch.groupValues[1] == "+") TcbDirection.IN else TcbDirection.OUT
        val amount = parseAmount(amountMatch.groupValues[3])
        if (amount <= 0L) return null

        val balanceMatch = BALANCE_REGEX.find(combined)
        val balanceAfter = balanceMatch?.groupValues?.getOrNull(1)
            ?.let { parseAmount(it) }
            ?.takeIf { it >= 0L }

        val accountMatch = ACCOUNT_REGEX.find(combined)
        val accountHint = accountMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()

        val extractedContent = extractContent(
            primaryBody = primaryBody,
            combined = combined,
            title = title,
            amountToken = amountMatch.value,
            accountToken = accountMatch?.value,
            balanceToken = balanceMatch?.value
        )

        val id = buildDedupId(direction, amount, balanceAfter, extractedContent, occurredAtMillis)
        return TcbTransaction(
            id = id,
            direction = direction,
            amount = amount,
            balanceAfter = balanceAfter,
            accountHint = accountHint,
            content = extractedContent,
            rawText = combined,
            occurredAtMillis = occurredAtMillis,
            sourcePackage = sourcePackage
        )
    }

    /**
     * Parses VND integer amounts formatted with commas or dots (e.g. "1,250,000", "500.000", "250000").
     */
    fun parseAmount(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val digitsOnly = raw.filter { it.isDigit() }
        return digitsOnly.toLongOrNull() ?: 0L
    }

    fun formatCurrency(amount: Long): String {
        val formatter = NumberFormat.getIntegerInstance(Locale("vi", "VN"))
        return "${formatter.format(amount)} ₫"
    }

    fun formatSignedCurrency(direction: TcbDirection, amount: Long): String {
        val prefix = if (direction == TcbDirection.IN) "+" else "-"
        return "$prefix${formatCurrency(amount)}"
    }

    fun formatDateTime(millis: Long): String {
        return SimpleDateFormat("dd/MM/yyyy • HH:mm", Locale("vi", "VN")).format(Date(millis))
    }

    /**
     * Resolves the effective query window for the selected mode.
     * - In CUSTOM mode, defaults to (checkpointMillis, now] (exclusive so boundary transactions
     *   are not double-counted).
     * - In DAY / MONTH / YEAR view-only modes, [periodOffset] shifts backward from the current
     *   period (0 = current, -1 = previous day/month/year, etc.).
     */
    fun resolveRange(
        period: TcbFilterPeriod,
        checkpointMillis: Long,
        customFromMillis: Long?,
        customToMillis: Long?,
        nowMillis: Long = System.currentTimeMillis(),
        periodOffset: Int = 0
    ): TcbDateRange {
        val safeOffset = periodOffset.coerceAtMost(0)
        return when (period) {
            TcbFilterPeriod.CUSTOM -> {
                val usingCheckpoint = customFromMillis == null && checkpointMillis > 0L
                val from = (customFromMillis ?: checkpointMillis).coerceAtLeast(0L)
                val to = customToMillis ?: nowMillis
                TcbDateRange(
                    fromMillis = from,
                    toMillis = if (from > 0L && to < from) from else to,
                    fromExclusive = usingCheckpoint
                )
            }
            TcbFilterPeriod.DAY -> {
                val cal = java.util.Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    add(java.util.Calendar.DAY_OF_YEAR, safeOffset)
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                }
                val start = cal.timeInMillis
                val end = if (safeOffset == 0) {
                    nowMillis
                } else {
                    cal.apply {
                        set(java.util.Calendar.HOUR_OF_DAY, 23)
                        set(java.util.Calendar.MINUTE, 59)
                        set(java.util.Calendar.SECOND, 59)
                        set(java.util.Calendar.MILLISECOND, 999)
                    }.timeInMillis
                }
                TcbDateRange(fromMillis = start, toMillis = end, fromExclusive = false)
            }
            TcbFilterPeriod.MONTH -> {
                val cal = java.util.Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    set(java.util.Calendar.DAY_OF_MONTH, 1)
                    add(java.util.Calendar.MONTH, safeOffset)
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                }
                val start = cal.timeInMillis
                val end = if (safeOffset == 0) {
                    nowMillis
                } else {
                    cal.apply {
                        add(java.util.Calendar.MONTH, 1)
                        add(java.util.Calendar.MILLISECOND, -1)
                    }.timeInMillis
                }
                TcbDateRange(fromMillis = start, toMillis = end, fromExclusive = false)
            }
            TcbFilterPeriod.YEAR -> {
                val cal = java.util.Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    set(java.util.Calendar.MONTH, java.util.Calendar.JANUARY)
                    set(java.util.Calendar.DAY_OF_MONTH, 1)
                    add(java.util.Calendar.YEAR, safeOffset)
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                }
                val start = cal.timeInMillis
                val end = if (safeOffset == 0) {
                    nowMillis
                } else {
                    cal.apply {
                        add(java.util.Calendar.YEAR, 1)
                        add(java.util.Calendar.MILLISECOND, -1)
                    }.timeInMillis
                }
                TcbDateRange(fromMillis = start, toMillis = end, fromExclusive = false)
            }
        }
    }

    fun formatPeriodTitle(
        period: TcbFilterPeriod,
        periodOffset: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val safeOffset = periodOffset.coerceAtMost(0)
        val cal = java.util.Calendar.getInstance().apply {
            timeInMillis = nowMillis
        }
        return when (period) {
            TcbFilterPeriod.DAY -> {
                cal.add(java.util.Calendar.DAY_OF_YEAR, safeOffset)
                val dateText = SimpleDateFormat("dd/MM/yyyy", Locale("vi", "VN")).format(cal.time)
                when (safeOffset) {
                    0 -> "Hôm nay • $dateText"
                    -1 -> "Hôm qua • $dateText"
                    else -> dateText
                }
            }
            TcbFilterPeriod.MONTH -> {
                cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
                cal.add(java.util.Calendar.MONTH, safeOffset)
                val monthText = SimpleDateFormat("MM/yyyy", Locale("vi", "VN")).format(cal.time)
                if (safeOffset == 0) "Tháng này • $monthText" else "Tháng $monthText"
            }
            TcbFilterPeriod.YEAR -> {
                cal.add(java.util.Calendar.YEAR, safeOffset)
                val year = cal.get(java.util.Calendar.YEAR)
                if (safeOffset == 0) "Năm nay • $year" else "Năm $year"
            }
            TcbFilterPeriod.CUSTOM -> "Tùy chỉnh"
        }
    }

    private data class DailyGapBucket(
        val accountKey: String,
        val dayKey: Int,
        var remainingOutAmount: Long
    )

    /**
     * Computes period totals, reconciles balance gaps per account grouped by calendar day,
     * and matches user-recorded withdrawals (FIFO) against negative daily gaps so
     * foreground in-app withdrawals are separated cleanly from remaining unknown gaps.
     */
    fun computeSummary(
        transactions: List<TcbTransaction>,
        baselineBalancesByAccount: Map<String, Long> = emptyMap(),
        withdrawals: List<TcbWithdrawal> = emptyList()
    ): TcbPeriodSummary {
        var totalIn = 0L
        var totalOut = 0L
        var countIn = 0
        var countOut = 0
        var inferredInCount = 0
        var inferredOutCount = 0
        var inferredInTotal = 0L
        var inferredOutTotal = 0L

        for (tx in transactions) {
            if (tx.direction == TcbDirection.IN) {
                totalIn += tx.amount
                countIn++
            } else {
                totalOut += tx.amount
                countOut++
            }
        }

        // Reconcile balance continuity chronologically per account and group gaps by calendar day
        val byAccount = transactions
            .sortedWith(compareBy<TcbTransaction> { it.occurredAtMillis }.thenBy { it.id })
            .groupBy { it.accountHint.trim() }

        val dailyCal = java.util.Calendar.getInstance()
        val negativeGapBuckets = mutableListOf<DailyGapBucket>()

        for ((accountKey, accountTxs) in byAccount) {
            var runningBalance: Long? = baselineBalancesByAccount[accountKey]
            val dailyNetGaps = linkedMapOf<Int, Long>()
            for (tx in accountTxs) {
                val balanceAfter = tx.balanceAfter
                if (balanceAfter != null) {
                    if (runningBalance != null) {
                        val expectedBefore = when (tx.direction) {
                            TcbDirection.IN -> balanceAfter - tx.amount
                            TcbDirection.OUT -> balanceAfter + tx.amount
                        }
                        val gap = expectedBefore - runningBalance
                        if (gap != 0L) {
                            dailyCal.timeInMillis = tx.occurredAtMillis
                            val dayKey = dailyCal.get(java.util.Calendar.YEAR) * 1000 +
                                dailyCal.get(java.util.Calendar.DAY_OF_YEAR)
                            dailyNetGaps[dayKey] = (dailyNetGaps[dayKey] ?: 0L) + gap
                        }
                    }
                    runningBalance = balanceAfter
                } else if (runningBalance != null) {
                    runningBalance += if (tx.direction == TcbDirection.IN) tx.amount else -tx.amount
                }
            }

            for ((dayKey, dailyGap) in dailyNetGaps) {
                when {
                    dailyGap > 0L -> {
                        totalIn += dailyGap
                        inferredInTotal += dailyGap
                        countIn++
                        inferredInCount++
                    }
                    dailyGap < 0L -> {
                        negativeGapBuckets.add(
                            DailyGapBucket(
                                accountKey = accountKey,
                                dayKey = dayKey,
                                remainingOutAmount = -dailyGap
                            )
                        )
                    }
                }
            }
        }

        // Match user-recorded withdrawals (FIFO across period) against negative daily gaps
        negativeGapBuckets.sortWith(compareBy<DailyGapBucket> { it.dayKey }.thenBy { it.accountKey })
        val sortedWithdrawals = withdrawals
            .filter { it.amount > 0L }
            .sortedWith(compareBy<TcbWithdrawal> { it.createdAtMillis }.thenBy { it.id })

        var withdrawalMatchedTotal = 0L
        var withdrawalPendingTotal = 0L
        for (withdrawal in sortedWithdrawals) {
            var remainingToMatch = withdrawal.amount
            var matchedAny = false
            val targetAccount = withdrawal.accountHint.trim()
            for (bucket in negativeGapBuckets) {
                if (bucket.remainingOutAmount <= 0L) continue
                if (targetAccount.isNotEmpty() && bucket.accountKey != targetAccount) continue
                val matched = minOf(remainingToMatch, bucket.remainingOutAmount)
                bucket.remainingOutAmount -= matched
                remainingToMatch -= matched
                withdrawalMatchedTotal += matched
                if (matched > 0L) matchedAny = true
                if (remainingToMatch == 0L) break
            }
            if (matchedAny) {
                countOut++
            }
            withdrawalPendingTotal += remainingToMatch
        }
        totalOut += withdrawalMatchedTotal

        // Remaining unmatched negative daily gaps stay as unknown outgoing transactions
        for (bucket in negativeGapBuckets) {
            if (bucket.remainingOutAmount > 0L) {
                totalOut += bucket.remainingOutAmount
                inferredOutTotal += bucket.remainingOutAmount
                countOut++
                inferredOutCount++
            }
        }

        val latestBalance = transactions
            .sortedByDescending { it.occurredAtMillis }
            .firstOrNull { it.balanceAfter != null }
            ?.balanceAfter

        return TcbPeriodSummary(
            totalIn = totalIn,
            totalOut = totalOut,
            net = totalIn - totalOut,
            countIn = countIn,
            countOut = countOut,
            latestBalance = latestBalance,
            inferredInCount = inferredInCount,
            inferredOutCount = inferredOutCount,
            inferredInTotal = inferredInTotal,
            inferredOutTotal = inferredOutTotal,
            withdrawalMatchedTotal = withdrawalMatchedTotal,
            withdrawalPendingTotal = withdrawalPendingTotal,
            withdrawalCount = sortedWithdrawals.size
        )
    }

    private fun extractContent(
        primaryBody: String,
        combined: String,
        title: String?,
        amountToken: String,
        accountToken: String?,
        balanceToken: String?
    ): String {
        val explicit = CONTENT_REGEX.find(combined)?.groupValues?.getOrNull(1)
            ?.lineSequence()
            ?.firstOrNull { it.isNotBlank() }
            ?.trim()
            ?.trimEnd('.')
        if (!explicit.isNullOrBlank()) return explicit

        var remainder = primaryBody
        if (amountToken.isNotBlank()) {
            remainder = remainder.replaceFirst(amountToken, " ")
        }
        if (!accountToken.isNullOrBlank()) {
            remainder = remainder.replaceFirst(accountToken, " ")
        }
        if (!balanceToken.isNullOrBlank()) {
            remainder = remainder.replaceFirst(balanceToken, " ")
        }
        val cleaned = remainder
            .replace(WHITESPACE_REGEX, " ")
            .trim(' ', '.', '-', ':', ',', ';', '|')
        return cleaned.ifBlank { primaryBody.ifBlank { title.orEmpty().trim() } }
    }

    private fun buildDedupId(
        direction: TcbDirection,
        amount: Long,
        balanceAfter: Long?,
        content: String,
        occurredAtMillis: Long
    ): String {
        // Bucket by minute to avoid duplicates when Android posts summary + expanded notifications
        val minuteBucket = occurredAtMillis / 60_000L
        val key = "${direction.name}|$amount|${balanceAfter ?: ""}|${content.lowercase(Locale.ROOT).trim()}|$minuteBucket"
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
