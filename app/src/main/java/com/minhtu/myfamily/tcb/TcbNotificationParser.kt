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

    val KNOWN_TCB_PACKAGES: Set<String> = setOf(
        "vn.com.techcombank.bb.app",
        "com.techcombank.mobile"
    )

    private val SIGNED_AMOUNT_REGEX = Regex(
        """([+-])\s*([\d.,]+)\s*(?:VND|VNĐ|đ|₫)?""",
        RegexOption.IGNORE_CASE
    )
    private val BALANCE_REGEX = Regex(
        """\b(?:SD|Số dư|So du)[:\s]*([\d.,]+)\s*(?:VND|VNĐ|đ|₫)?""",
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

    fun isTcbPackage(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        return packageName in KNOWN_TCB_PACKAGES ||
            packageName.contains("techcombank", ignoreCase = true)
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

        val amountMatch = SIGNED_AMOUNT_REGEX.findAll(combined)
            .firstOrNull { match ->
                val rawNum = match.groupValues[2]
                parseAmount(rawNum) > 0L
            } ?: return null

        val direction = if (amountMatch.groupValues[1] == "+") TcbDirection.IN else TcbDirection.OUT
        val amount = parseAmount(amountMatch.groupValues[2])
        if (amount <= 0L) return null

        val balanceAfter = BALANCE_REGEX.find(combined)?.groupValues?.getOrNull(1)
            ?.let { parseAmount(it) }
            ?.takeIf { it >= 0L }

        val accountHint = ACCOUNT_REGEX.find(combined)?.groupValues?.getOrNull(1)?.trim().orEmpty()

        val extractedContent = CONTENT_REGEX.find(combined)?.groupValues?.getOrNull(1)
            ?.lineSequence()
            ?.firstOrNull { it.isNotBlank() }
            ?.trim()
            ?.trimEnd('.')
            .orEmpty()
            .ifBlank { primaryBody.ifBlank { title.orEmpty().trim() } }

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

    fun computeSummary(transactions: List<TcbTransaction>): TcbPeriodSummary {
        var totalIn = 0L
        var totalOut = 0L
        var countIn = 0
        var countOut = 0
        for (tx in transactions) {
            if (tx.direction == TcbDirection.IN) {
                totalIn += tx.amount
                countIn++
            } else {
                totalOut += tx.amount
                countOut++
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
            latestBalance = latestBalance
        )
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
