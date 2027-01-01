package com.minhtu.myfamily.tcb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TcbNotificationParserTest {

    @Test
    fun matchesTargetPackage_requiresExactUserSelectedPackage() {
        assertTrue(TcbNotificationParser.matchesTargetPackage("vn.com.techcombank.bb.app", "vn.com.techcombank.bb.app"))
        assertTrue(TcbNotificationParser.matchesTargetPackage("com.any.new.bank.app", "com.any.new.bank.app"))
        assertFalse(TcbNotificationParser.matchesTargetPackage("vn.com.techcombank.bb.app", "com.other.app"))
        assertFalse(TcbNotificationParser.matchesTargetPackage("vn.com.techcombank.bb.app", null))
        assertFalse(TcbNotificationParser.matchesTargetPackage("vn.com.techcombank.bb.app", "   "))
        assertFalse(TcbNotificationParser.matchesTargetPackage(null, "vn.com.techcombank.bb.app"))
    }

    @Test
    fun parse_incomingTransferWithBalanceAndContent() {
        val tx = TcbNotificationParser.parse(
            title = "Biến động số dư",
            text = "TK 1903****6789 +1,500,000 VND. SD: 12,450,000 VND. ND: Minh Tu chuyen tien an toi",
            occurredAtMillis = 1_735_570_000_000L
        )
        assertNotNull(tx)
        assertEquals(TcbDirection.IN, tx!!.direction)
        assertEquals(1_500_000L, tx.amount)
        assertEquals(12_450_000L, tx.balanceAfter)
        assertEquals("1903****6789", tx.accountHint)
        assertEquals("Minh Tu chuyen tien an toi", tx.content)
    }

    @Test
    fun parse_outgoingTransferWithDotSeparatorsAndCurrencySymbol() {
        val tx = TcbNotificationParser.parse(
            title = "Techcombank",
            text = "TK 1903123456 -250.000 ₫. Số dư: 12.200.000 ₫. Nội dung: Mua tra sua",
            occurredAtMillis = 1_735_570_100_000L
        )
        assertNotNull(tx)
        assertEquals(TcbDirection.OUT, tx!!.direction)
        assertEquals(250_000L, tx.amount)
        assertEquals(12_200_000L, tx.balanceAfter)
        assertEquals("1903123456", tx.accountHint)
        assertEquals("Mua tra sua", tx.content)
    }

    @Test
    fun parse_prefersBigTextOverTruncatedText() {
        val tx = TcbNotificationParser.parse(
            title = "Biến động số dư",
            text = "TK 1903****6789 +500,000 VND...",
            bigText = "TK 1903****6789 +500,000 VND. SD: 5,000,000 VND. ND: Tra tien cafe cuoi tuan",
            occurredAtMillis = 1_735_570_200_000L
        )
        assertNotNull(tx)
        assertEquals(500_000L, tx!!.amount)
        assertEquals(5_000_000L, tx.balanceAfter)
        assertEquals("Tra tien cafe cuoi tuan", tx.content)
    }

    @Test
    fun parse_ignoresOtpAndPromotions() {
        val otp = TcbNotificationParser.parse(
            title = "Smart OTP",
            text = "Mã xác thực OTP của bạn là 123456. Không chia sẻ mã này cho ai."
        )
        val promo = TcbNotificationParser.parse(
            title = "Ưu đãi Techcombank",
            text = "Hoàn tiền lên đến 500,000 VND khi thanh toán cuối tuần."
        )
        assertNull(otp)
        assertNull(promo)
    }

    @Test
    fun parse_dedupIdMatchesWithinSameMinuteAndDiffersAcrossMinutes() {
        val tx1 = TcbNotificationParser.parse(
            title = "TCB",
            text = "+100,000 VND. SD: 1,000,000 VND. ND: Test",
            occurredAtMillis = 60_000L * 100 + 1_000L
        )!!
        val tx2 = TcbNotificationParser.parse(
            title = "TCB",
            text = "+100,000 VND. SD: 1,000,000 VND. ND: Test",
            occurredAtMillis = 60_000L * 100 + 45_000L
        )!!
        val tx3 = TcbNotificationParser.parse(
            title = "TCB",
            text = "+100,000 VND. SD: 1,000,000 VND. ND: Test",
            occurredAtMillis = 60_000L * 101 + 1_000L
        )!!
        assertEquals(tx1.id, tx2.id)
        assertNotEquals(tx1.id, tx3.id)
    }

    @Test
    fun computeSummary_calculatesTotalsNetCountsAndLatestBalance() {
        val t1 = TcbNotificationParser.parse(
            title = "TCB",
            text = "+1,000,000 VND. SD: 5,000,000 VND. ND: Luong",
            occurredAtMillis = 1_000L
        )!!
        val t2 = TcbNotificationParser.parse(
            title = "TCB",
            text = "-350,000 VND. SD: 4,650,000 VND. ND: An trua",
            occurredAtMillis = 61_000L
        )!!
        val t3 = TcbNotificationParser.parse(
            title = "TCB",
            text = "-150,000 VND. ND: Cafe",
            occurredAtMillis = 121_000L
        )!!
        val summary = TcbNotificationParser.computeSummary(listOf(t1, t2, t3))
        assertEquals(1_000_000L, summary.totalIn)
        assertEquals(500_000L, summary.totalOut)
        assertEquals(500_000L, summary.net)
        assertEquals(1, summary.countIn)
        assertEquals(2, summary.countOut)
        assertEquals(4_650_000L, summary.latestBalance)
    }

    @Test
    fun parse_realTcbScreenshot_amountInTitle() {
        val tx = TcbNotificationParser.parse(
            title = "+ VND 71,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 22,262,784\nMS00P00000001619749,LE THI THU,TRAN TAN LOC CHUYEN KHOAN-010127-07:57:46 7001ASCB02334SNM",
            occurredAtMillis = 1_798_761_466_000L
        )
        assertNotNull(tx)
        assertEquals(TcbDirection.IN, tx!!.direction)
        assertEquals(71_000L, tx.amount)
        assertEquals(22_262_784L, tx.balanceAfter)
        assertEquals("9029071966", tx.accountHint)
        assertEquals(
            "MS00P00000001619749,LE THI THU,TRAN TAN LOC CHUYEN KHOAN-010127-07:57:46 7001ASCB02334SNM",
            tx.content
        )
    }

    @Test
    fun parse_realTcbScreenshot_allInBodyWithLineBreaks() {
        val tx = TcbNotificationParser.parse(
            title = "Techcombank",
            text = """
                + VND 71,000
                Tài khoản:
                9029071966
                Số dư: VND
                22,262,784
                MS00P00000001619749,LE THI
                THU,TRAN TAN LOC
                CHUYEN KHOAN-010127-07:57:46
                7001ASCB02334SNM
            """.trimIndent(),
            occurredAtMillis = 1_798_761_466_000L
        )
        assertNotNull(tx)
        assertEquals(TcbDirection.IN, tx!!.direction)
        assertEquals(71_000L, tx.amount)
        assertEquals(22_262_784L, tx.balanceAfter)
        assertEquals("9029071966", tx.accountHint)
        assertEquals(
            "MS00P00000001619749,LE THI THU,TRAN TAN LOC CHUYEN KHOAN-010127-07:57:46 7001ASCB02334SNM",
            tx.content
        )
    }

    @Test
    fun parse_realTcbFormat_outgoingTransfer() {
        val tx = TcbNotificationParser.parse(
            title = "- VND 250,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 22,012,784\nTHANH TOAN QR CUA HANG ABC-010127-08:15:10",
            occurredAtMillis = 1_798_762_510_000L
        )
        assertNotNull(tx)
        assertEquals(TcbDirection.OUT, tx!!.direction)
        assertEquals(250_000L, tx.amount)
        assertEquals(22_012_784L, tx.balanceAfter)
        assertEquals("9029071966", tx.accountHint)
        assertEquals("THANH TOAN QR CUA HANG ABC-010127-08:15:10", tx.content)
    }

    @Test
    fun parse_ignoresHyphenatedDateOrReferenceCodesWithoutSignedAmount() {
        val tx = TcbNotificationParser.parse(
            title = "Techcombank",
            text = "Tài khoản: 9029071966\nCHUYEN KHOAN-010127-07:57:46 7001ASCB02334SNM"
        )
        assertNull(tx)
    }

    @Test
    fun parse_prefersCurrencyTaggedAmountOverPlainSignedNumber() {
        val tx = TcbNotificationParser.parse(
            title = "Techcombank",
            text = "Ref +12345\n+ VND 71,000\nTài khoản: 9029071966\nSố dư: VND 22,262,784\nTest chuyen tien"
        )
        assertNotNull(tx)
        assertEquals(TcbDirection.IN, tx!!.direction)
        assertEquals(71_000L, tx.amount)
        assertEquals(22_262_784L, tx.balanceAfter)
    }

    @Test
    fun resolveRange_customDefaultsToExclusiveCheckpointToNow() {
        val checkpoint = 1_798_700_000_000L
        val now = 1_798_760_000_000L
        val range = TcbNotificationParser.resolveRange(
            period = TcbFilterPeriod.CUSTOM,
            checkpointMillis = checkpoint,
            customFromMillis = null,
            customToMillis = null,
            nowMillis = now
        )
        assertEquals(checkpoint, range.fromMillis)
        assertEquals(now, range.toMillis)
        assertTrue(range.fromExclusive)
    }

    @Test
    fun resolveRange_customWithoutCheckpointStartsFromBeginningInclusive() {
        val now = 1_798_760_000_000L
        val range = TcbNotificationParser.resolveRange(
            period = TcbFilterPeriod.CUSTOM,
            checkpointMillis = 0L,
            customFromMillis = null,
            customToMillis = null,
            nowMillis = now
        )
        assertEquals(0L, range.fromMillis)
        assertEquals(now, range.toMillis)
        assertFalse(range.fromExclusive)
    }

    @Test
    fun resolveRange_customExplicitFromAndToAreInclusiveAndClamped() {
        val customFrom = 1_798_750_000_000L
        val earlierTo = 1_798_740_000_000L
        val range = TcbNotificationParser.resolveRange(
            period = TcbFilterPeriod.CUSTOM,
            checkpointMillis = 1_798_700_000_000L,
            customFromMillis = customFrom,
            customToMillis = earlierTo,
            nowMillis = 1_798_760_000_000L
        )
        assertEquals(customFrom, range.fromMillis)
        assertEquals(customFrom, range.toMillis)
        assertFalse(range.fromExclusive)
    }

    @Test
    fun resolveRange_dayStartsAtMidnightAndEndsNowOrEndOfPreviousDay() {
        val cal = java.util.Calendar.getInstance().apply {
            set(2027, java.util.Calendar.JANUARY, 5, 14, 30, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis
        val today = TcbNotificationParser.resolveRange(
            period = TcbFilterPeriod.DAY,
            checkpointMillis = 0L,
            customFromMillis = null,
            customToMillis = null,
            nowMillis = now,
            periodOffset = 0
        )
        val todayStart = java.util.Calendar.getInstance().apply { timeInMillis = today.fromMillis }
        assertEquals(5, todayStart.get(java.util.Calendar.DAY_OF_MONTH))
        assertEquals(0, todayStart.get(java.util.Calendar.HOUR_OF_DAY))
        assertEquals(now, today.toMillis)
        assertFalse(today.fromExclusive)

        val yesterday = TcbNotificationParser.resolveRange(
            period = TcbFilterPeriod.DAY,
            checkpointMillis = 0L,
            customFromMillis = null,
            customToMillis = null,
            nowMillis = now,
            periodOffset = -1
        )
        val yStart = java.util.Calendar.getInstance().apply { timeInMillis = yesterday.fromMillis }
        val yEnd = java.util.Calendar.getInstance().apply { timeInMillis = yesterday.toMillis }
        assertEquals(4, yStart.get(java.util.Calendar.DAY_OF_MONTH))
        assertEquals(0, yStart.get(java.util.Calendar.HOUR_OF_DAY))
        assertEquals(4, yEnd.get(java.util.Calendar.DAY_OF_MONTH))
        assertEquals(23, yEnd.get(java.util.Calendar.HOUR_OF_DAY))
        assertEquals(59, yEnd.get(java.util.Calendar.MINUTE))
    }

    @Test
    fun resolveRange_monthAndYearPreviousPeriods() {
        val now = java.util.Calendar.getInstance().apply {
            set(2027, java.util.Calendar.JANUARY, 15, 10, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        val prevMonth = TcbNotificationParser.resolveRange(
            period = TcbFilterPeriod.MONTH,
            checkpointMillis = 0L,
            customFromMillis = null,
            customToMillis = null,
            nowMillis = now,
            periodOffset = -1
        )
        val pmStart = java.util.Calendar.getInstance().apply { timeInMillis = prevMonth.fromMillis }
        val pmEnd = java.util.Calendar.getInstance().apply { timeInMillis = prevMonth.toMillis }
        assertEquals(2026, pmStart.get(java.util.Calendar.YEAR))
        assertEquals(java.util.Calendar.DECEMBER, pmStart.get(java.util.Calendar.MONTH))
        assertEquals(1, pmStart.get(java.util.Calendar.DAY_OF_MONTH))
        assertEquals(31, pmEnd.get(java.util.Calendar.DAY_OF_MONTH))

        val prevYear = TcbNotificationParser.resolveRange(
            period = TcbFilterPeriod.YEAR,
            checkpointMillis = 0L,
            customFromMillis = null,
            customToMillis = null,
            nowMillis = now,
            periodOffset = -1
        )
        val pyStart = java.util.Calendar.getInstance().apply { timeInMillis = prevYear.fromMillis }
        val pyEnd = java.util.Calendar.getInstance().apply { timeInMillis = prevYear.toMillis }
        assertEquals(2026, pyStart.get(java.util.Calendar.YEAR))
        assertEquals(java.util.Calendar.JANUARY, pyStart.get(java.util.Calendar.MONTH))
        assertEquals(2026, pyEnd.get(java.util.Calendar.YEAR))
        assertEquals(java.util.Calendar.DECEMBER, pyEnd.get(java.util.Calendar.MONTH))
        assertEquals(31, pyEnd.get(java.util.Calendar.DAY_OF_MONTH))

        assertEquals("Hôm nay • 15/01/2027", TcbNotificationParser.formatPeriodTitle(TcbFilterPeriod.DAY, 0, now))
        assertEquals("Hôm qua • 14/01/2027", TcbNotificationParser.formatPeriodTitle(TcbFilterPeriod.DAY, -1, now))
        assertEquals("Tháng này • 01/2027", TcbNotificationParser.formatPeriodTitle(TcbFilterPeriod.MONTH, 0, now))
        assertEquals("Tháng 12/2026", TcbNotificationParser.formatPeriodTitle(TcbFilterPeriod.MONTH, -1, now))
        assertEquals("Năm nay • 2027", TcbNotificationParser.formatPeriodTitle(TcbFilterPeriod.YEAR, 0, now))
        assertEquals("Năm 2026", TcbNotificationParser.formatPeriodTitle(TcbFilterPeriod.YEAR, -1, now))
    }

    @Test
    fun computeSummary_detectsMissingOutgoingInAppTransaction() {
        val t1 = TcbNotificationParser.parse(
            title = "+ VND 1,000,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 10,000,000\nLuong",
            occurredAtMillis = 60_000L * 10
        )!!
        // User opens TCB in foreground and transfers -500,000 (no notification captured)
        val t2 = TcbNotificationParser.parse(
            title = "+ VND 200,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 9,700,000\nHoan tien",
            occurredAtMillis = 60_000L * 20
        )!!
        val summary = TcbNotificationParser.computeSummary(listOf(t1, t2))
        assertEquals(1_200_000L, summary.totalIn)
        assertEquals(500_000L, summary.totalOut)
        assertEquals(700_000L, summary.net)
        assertEquals(2, summary.countIn)
        assertEquals(1, summary.countOut)
        assertEquals(0, summary.inferredInCount)
        assertEquals(1, summary.inferredOutCount)
        assertEquals(0L, summary.inferredInTotal)
        assertEquals(500_000L, summary.inferredOutTotal)
        assertEquals(9_700_000L, summary.latestBalance)
    }

    @Test
    fun computeSummary_detectsMissingIncomingInAppTransaction() {
        val t1 = TcbNotificationParser.parse(
            title = "- VND 100,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 5,000,000\nAn sang",
            occurredAtMillis = 60_000L * 10
        )!!
        // User receives +300,000 while app in foreground (no notification captured)
        val t2 = TcbNotificationParser.parse(
            title = "- VND 50,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 5,250,000\nCafe",
            occurredAtMillis = 60_000L * 20
        )!!
        val summary = TcbNotificationParser.computeSummary(listOf(t1, t2))
        assertEquals(300_000L, summary.totalIn)
        assertEquals(150_000L, summary.totalOut)
        assertEquals(150_000L, summary.net)
        assertEquals(1, summary.inferredInCount)
        assertEquals(0, summary.inferredOutCount)
        assertEquals(300_000L, summary.inferredInTotal)
        assertEquals(0L, summary.inferredOutTotal)
    }

    @Test
    fun computeSummary_detectsGapAcrossCheckpointUsingBaselineBalance() {
        val txAfterCheckpoint = TcbNotificationParser.parse(
            title = "+ VND 100,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 9,600,000\nBan tra tien",
            occurredAtMillis = 60_000L * 30
        )!!
        val summary = TcbNotificationParser.computeSummary(
            transactions = listOf(txAfterCheckpoint),
            baselineBalancesByAccount = mapOf("9029071966" to 10_000_000L)
        )
        assertEquals(100_000L, summary.totalIn)
        assertEquals(500_000L, summary.totalOut)
        assertEquals(-400_000L, summary.net)
        assertEquals(1, summary.inferredOutCount)
        assertEquals(500_000L, summary.inferredOutTotal)
    }

    @Test
    fun computeSummary_nullBalanceIntermediateDoesNotCreateFalseGap() {
        val t1 = TcbNotificationParser.parse(
            title = "+ VND 1,000,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 10,000,000\nLuong",
            occurredAtMillis = 60_000L * 10
        )!!
        val t2NoBalance = TcbNotificationParser.parse(
            title = "- VND 500,000",
            text = "Tài khoản: 9029071966\nChuyen khoan",
            occurredAtMillis = 60_000L * 15
        )!!
        val t3 = TcbNotificationParser.parse(
            title = "+ VND 200,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 9,700,000\nHoan tien",
            occurredAtMillis = 60_000L * 20
        )!!
        val summary = TcbNotificationParser.computeSummary(listOf(t1, t2NoBalance, t3))
        assertEquals(1_200_000L, summary.totalIn)
        assertEquals(500_000L, summary.totalOut)
        assertEquals(700_000L, summary.net)
        assertEquals(0, summary.inferredInCount)
        assertEquals(0, summary.inferredOutCount)
    }

    @Test
    fun computeSummary_doesNotCrossReconcileDifferentAccounts() {
        val accA = TcbNotificationParser.parse(
            title = "+ VND 100,000",
            text = "Tài khoản: 111111\nSố dư: VND 1,000,000\nA",
            occurredAtMillis = 60_000L * 10
        )!!
        val accB = TcbNotificationParser.parse(
            title = "+ VND 100,000",
            text = "Tài khoản: 222222\nSố dư: VND 50,000,000\nB",
            occurredAtMillis = 60_000L * 20
        )!!
        val summary = TcbNotificationParser.computeSummary(listOf(accA, accB))
        assertEquals(200_000L, summary.totalIn)
        assertEquals(0L, summary.totalOut)
        assertEquals(0, summary.inferredInCount)
        assertEquals(0, summary.inferredOutCount)
    }

    @Test
    fun computeSummary_groupsMultipleUnknownGapsWithinSameDayIntoOneNetEntry() {
        val base = java.util.Calendar.getInstance().apply {
            set(2027, java.util.Calendar.JANUARY, 1, 8, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val t1 = TcbNotificationParser.parse(
            title = "+ VND 100,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 10,000,000\nT1",
            occurredAtMillis = base
        )!!
        // Unknown -500,000 before T2
        val t2 = TcbNotificationParser.parse(
            title = "+ VND 100,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 9,600,000\nT2",
            occurredAtMillis = base + 3_600_000L
        )!!
        // Unknown +200,000 before T3
        val t3 = TcbNotificationParser.parse(
            title = "+ VND 100,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 9,900,000\nT3",
            occurredAtMillis = base + 7_200_000L
        )!!
        // Unknown -300,000 before T4
        val t4 = TcbNotificationParser.parse(
            title = "+ VND 100,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 9,700,000\nT4",
            occurredAtMillis = base + 10_800_000L
        )!!
        val summary = TcbNotificationParser.computeSummary(listOf(t1, t2, t3, t4))
        // Net unknown for the day: -500,000 + 200,000 - 300,000 = -600,000 (1 inferred OUT)
        assertEquals(400_000L, summary.totalIn)
        assertEquals(600_000L, summary.totalOut)
        assertEquals(-200_000L, summary.net)
        assertEquals(0, summary.inferredInCount)
        assertEquals(1, summary.inferredOutCount)
        assertEquals(600_000L, summary.inferredOutTotal)
        assertEquals(4, summary.countIn)
        assertEquals(1, summary.countOut)
    }

    @Test
    fun computeSummary_keepsUnknownGapsSeparateAcrossDifferentDays() {
        val day1 = java.util.Calendar.getInstance().apply {
            set(2027, java.util.Calendar.JANUARY, 1, 9, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val day2 = day1 + 24L * 3_600_000L
        val t1 = TcbNotificationParser.parse(
            title = "+ VND 100,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 10,000,000\nT1",
            occurredAtMillis = day1
        )!!
        // Unknown -500,000 on day 1
        val t2 = TcbNotificationParser.parse(
            title = "+ VND 100,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 9,600,000\nT2",
            occurredAtMillis = day1 + 3_600_000L
        )!!
        // Unknown -200,000 on day 2
        val t3 = TcbNotificationParser.parse(
            title = "+ VND 100,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 9,500,000\nT3",
            occurredAtMillis = day2
        )!!
        val summary = TcbNotificationParser.computeSummary(listOf(t1, t2, t3))
        assertEquals(300_000L, summary.totalIn)
        assertEquals(700_000L, summary.totalOut)
        assertEquals(0, summary.inferredInCount)
        assertEquals(2, summary.inferredOutCount)
        assertEquals(700_000L, summary.inferredOutTotal)
    }

    @Test
    fun computeSummary_splitsWithdrawalFromRemainingUnknownGap() {
        val day1 = java.util.Calendar.getInstance().apply {
            set(2027, java.util.Calendar.JANUARY, 1, 9, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val t1 = TcbNotificationParser.parse(
            title = "+ VND 100,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 10,000,000\nT1",
            occurredAtMillis = day1
        )!!
        // Gap of -800,000 before T2
        val t2 = TcbNotificationParser.parse(
            title = "+ VND 100,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 9,300,000\nT2",
            occurredAtMillis = day1 + 3_600_000L
        )!!
        val withdrawal = TcbWithdrawal(
            id = "w1",
            amount = 500_000L,
            note = "Rút tiền",
            createdAtMillis = day1 + 1_800_000L
        )
        val summary = TcbNotificationParser.computeSummary(
            transactions = listOf(t1, t2),
            withdrawals = listOf(withdrawal)
        )
        assertEquals(200_000L, summary.totalIn)
        assertEquals(800_000L, summary.totalOut)
        assertEquals(-600_000L, summary.net)
        assertEquals(500_000L, summary.withdrawalMatchedTotal)
        assertEquals(0L, summary.withdrawalPendingTotal)
        assertEquals(1, summary.withdrawalCount)
        assertEquals(1, summary.inferredOutCount)
        assertEquals(300_000L, summary.inferredOutTotal)
    }

    @Test
    fun computeSummary_keepsWithdrawalPendingWhenNoGapYet() {
        val day1 = java.util.Calendar.getInstance().apply {
            set(2027, java.util.Calendar.JANUARY, 1, 9, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val t1 = TcbNotificationParser.parse(
            title = "+ VND 100,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 10,000,000\nT1",
            occurredAtMillis = day1
        )!!
        val withdrawal = TcbWithdrawal(
            id = "w1",
            amount = 500_000L,
            note = "Rút tiền",
            createdAtMillis = day1 + 1_800_000L
        )
        val summary = TcbNotificationParser.computeSummary(
            transactions = listOf(t1),
            withdrawals = listOf(withdrawal)
        )
        assertEquals(100_000L, summary.totalIn)
        assertEquals(0L, summary.totalOut)
        assertEquals(100_000L, summary.net)
        assertEquals(0L, summary.withdrawalMatchedTotal)
        assertEquals(500_000L, summary.withdrawalPendingTotal)
        assertEquals(1, summary.withdrawalCount)
        assertEquals(0, summary.inferredOutCount)
    }

    @Test
    fun computeSummary_carriesWithdrawalAcrossDaysFifo() {
        val day1 = java.util.Calendar.getInstance().apply {
            set(2027, java.util.Calendar.JANUARY, 1, 22, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val day2 = day1 + 12L * 3_600_000L
        val t1 = TcbNotificationParser.parse(
            title = "+ VND 100,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 10,000,000\nT1",
            occurredAtMillis = day1
        )!!
        // Mom withdraws 500k on Day 1 night
        val withdrawal = TcbWithdrawal(
            id = "w1",
            amount = 500_000L,
            note = "Rút tiền tối",
            createdAtMillis = day1 + 1_800_000L
        )
        // Next morning customer buys +100k, revealing gap -500k
        val t2 = TcbNotificationParser.parse(
            title = "+ VND 100,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 9,600,000\nT2",
            occurredAtMillis = day2
        )!!
        val summary = TcbNotificationParser.computeSummary(
            transactions = listOf(t1, t2),
            withdrawals = listOf(withdrawal)
        )
        assertEquals(200_000L, summary.totalIn)
        assertEquals(500_000L, summary.totalOut)
        assertEquals(-300_000L, summary.net)
        assertEquals(500_000L, summary.withdrawalMatchedTotal)
        assertEquals(0L, summary.withdrawalPendingTotal)
        assertEquals(0, summary.inferredOutCount)
        assertEquals(0L, summary.inferredOutTotal)
    }

    @Test
    fun computeSummary_partialMatchLeavesRemainderPending() {
        val day1 = java.util.Calendar.getInstance().apply {
            set(2027, java.util.Calendar.JANUARY, 1, 9, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val t1 = TcbNotificationParser.parse(
            title = "+ VND 100,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 10,000,000\nT1",
            occurredAtMillis = day1
        )!!
        // Only -300,000 gap revealed so far
        val t2 = TcbNotificationParser.parse(
            title = "+ VND 100,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 9,800,000\nT2",
            occurredAtMillis = day1 + 3_600_000L
        )!!
        val withdrawal = TcbWithdrawal(
            id = "w1",
            amount = 500_000L,
            note = "Rút tiền",
            createdAtMillis = day1 + 1_800_000L
        )
        val summary = TcbNotificationParser.computeSummary(
            transactions = listOf(t1, t2),
            withdrawals = listOf(withdrawal)
        )
        assertEquals(300_000L, summary.totalOut)
        assertEquals(300_000L, summary.withdrawalMatchedTotal)
        assertEquals(200_000L, summary.withdrawalPendingTotal)
        assertEquals(0, summary.inferredOutCount)
    }

    @Test
    fun computeSummary_withdrawalWithEmptyDayMatchesNextDayUsingBaselineBalance() {
        val day0 = java.util.Calendar.getInstance().apply {
            set(2027, java.util.Calendar.JANUARY, 1, 20, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val day1 = day0 + 14L * 3_600_000L // Jan 2 10:00 — NO notifications all day
        val day2 = day0 + 37L * 3_600_000L // Jan 3 09:00 — first customer transfer arrives

        val withdrawalDay1 = TcbWithdrawal(
            id = "w_overnight",
            amount = 500_000L,
            note = "Rút tiền mặt",
            createdAtMillis = day1
        )
        // While still on Day 1 with 0 notifications: stays pending, no crash, no false unknown
        val day1Summary = TcbNotificationParser.computeSummary(
            transactions = emptyList(),
            baselineBalancesByAccount = mapOf("9029071966" to 10_000_000L),
            withdrawals = listOf(withdrawalDay1)
        )
        assertEquals(0L, day1Summary.totalOut)
        assertEquals(0L, day1Summary.withdrawalMatchedTotal)
        assertEquals(500_000L, day1Summary.withdrawalPendingTotal)
        assertEquals(0, day1Summary.inferredInCount)
        assertEquals(0, day1Summary.inferredOutCount)

        // On Day 2 when customer transfers +100,000 (balance drops to 9,600,000): matches cleanly
        val day2Tx = TcbNotificationParser.parse(
            title = "+ VND 100,000",
            text = "Tài khoản: 9029071966\nSố dư: VND 9,600,000\nKhach mua hang",
            occurredAtMillis = day2
        )!!
        val day2Summary = TcbNotificationParser.computeSummary(
            transactions = listOf(day2Tx),
            baselineBalancesByAccount = mapOf("9029071966" to 10_000_000L),
            withdrawals = listOf(withdrawalDay1)
        )
        assertEquals(100_000L, day2Summary.totalIn)
        assertEquals(500_000L, day2Summary.totalOut)
        assertEquals(-400_000L, day2Summary.net)
        assertEquals(500_000L, day2Summary.withdrawalMatchedTotal)
        assertEquals(0L, day2Summary.withdrawalPendingTotal)
        assertEquals(0, day2Summary.inferredOutCount)
        assertEquals(0L, day2Summary.inferredOutTotal)
    }

    @Test
    fun computeSummary_withdrawalWithZeroTransactionsAndNoBaselineDoesNotCrash() {
        val withdrawal = TcbWithdrawal(
            id = "w_first",
            amount = 200_000L,
            note = "Rút tiền",
            createdAtMillis = 1_798_760_000_000L
        )
        val summary = TcbNotificationParser.computeSummary(
            transactions = emptyList(),
            baselineBalancesByAccount = emptyMap(),
            withdrawals = listOf(withdrawal)
        )
        assertEquals(0L, summary.totalIn)
        assertEquals(0L, summary.totalOut)
        assertEquals(0L, summary.net)
        assertEquals(0L, summary.withdrawalMatchedTotal)
        assertEquals(200_000L, summary.withdrawalPendingTotal)
        assertEquals(1, summary.withdrawalCount)
        assertEquals(0, summary.inferredInCount)
        assertEquals(0, summary.inferredOutCount)
    }
}
