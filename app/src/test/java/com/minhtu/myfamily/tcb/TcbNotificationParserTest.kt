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
}
