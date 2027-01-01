package com.minhtu.myfamily.qr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class VietQrParserTest {

    @Test
    fun parse_techcombankVietQrPayload() {
        val beneficiary = "000697040701109029071966"
        val merchant = "0010A000000727" +
            "01${beneficiary.length.toString().padStart(2, '0')}$beneficiary" +
            "0208QRIBFTTA"
        val owner = "LE THI THU"
        val payload = "000201010211" +
            "38${merchant.length.toString().padStart(2, '0')}$merchant" +
            "53037045802VN" +
            "59${owner.length.toString().padStart(2, '0')}$owner" +
            "6304ABCD"

        val info = VietQrParser.parse(payload)
        assertNotNull(info)
        assertEquals("970407", info!!.bankBin)
        assertEquals("9029071966", info.accountNumber)
        assertEquals("LE THI THU", info.accountName)
        assertNotNull(info.bankInfo)
        assertEquals("TCB", info.bankInfo!!.shortCode)
        assertEquals("Techcombank", info.bankInfo!!.displayName)
    }

    @Test
    fun parse_vietcombankWithoutOwnerName() {
        val beneficiary = "000697043601130071001234567"
        val merchant = "0010A000000727" +
            "01${beneficiary.length.toString().padStart(2, '0')}$beneficiary" +
            "0208QRIBFTTA"
        val payload = "000201010211" +
            "38${merchant.length.toString().padStart(2, '0')}$merchant" +
            "53037045802VN63041234"

        val info = VietQrParser.parse(payload)
        assertNotNull(info)
        assertEquals("970436", info!!.bankBin)
        assertEquals("0071001234567", info.accountNumber)
        assertEquals("", info.accountName)
        assertEquals("VCB", info.bankInfo?.shortCode)
    }

    @Test
    fun parse_returnsNullForNonVietQrText() {
        assertNull(VietQrParser.parse("https://example.com"))
        assertNull(VietQrParser.parse("   "))
        assertNull(VietQrParser.parse(null))
    }

    @Test
    fun deriveShortCode_handlesKnownAndCustomNames() {
        assertEquals("TCB", VietnameseBankDirectory.deriveShortCode("Techcombank"))
        assertEquals("VCB", VietnameseBankDirectory.deriveShortCode("Vietcombank"))
        assertEquals("NHM", VietnameseBankDirectory.deriveShortCode("Ngân Hàng Mới"))
        assertEquals("ABCD", VietnameseBankDirectory.deriveShortCode("abcdef"))
    }
}
