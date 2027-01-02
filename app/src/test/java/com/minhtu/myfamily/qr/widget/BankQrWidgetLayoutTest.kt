package com.minhtu.myfamily.qr.widget

import com.minhtu.myfamily.qr.widget.BankQrWidgetProvider.QrWidgetLayoutMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class BankQrWidgetLayoutTest {

    private companion object {
        const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
    }

    @Test
    fun resolveLayoutModeClassifiesSizesCorrectly() {
        assertEquals(QrWidgetLayoutMode.TINY_1X1, BankQrWidgetProvider.resolveLayoutMode(70, 70))
        assertEquals(QrWidgetLayoutMode.TINY_1X1, BankQrWidgetProvider.resolveLayoutMode(110, 140))
        // 2x2 widget also uses the compact QR + arrows layout
        assertEquals(QrWidgetLayoutMode.TINY_1X1, BankQrWidgetProvider.resolveLayoutMode(165, 165))
        assertEquals(QrWidgetLayoutMode.TINY_1X1, BankQrWidgetProvider.resolveLayoutMode(220, 220))
        assertEquals(QrWidgetLayoutMode.COMPACT_4X1, BankQrWidgetProvider.resolveLayoutMode(320, 70))
        assertEquals(QrWidgetLayoutMode.COMPACT_4X1, BankQrWidgetProvider.resolveLayoutMode(250, 96))
        assertEquals(QrWidgetLayoutMode.REGULAR, BankQrWidgetProvider.resolveLayoutMode(320, 140))
        assertEquals(QrWidgetLayoutMode.REGULAR, BankQrWidgetProvider.resolveLayoutMode(250, 110))
    }

    @Test
    fun selectVisibleWindowIndicesCentersActiveItem() {
        assertEquals(listOf(0, 1), BankQrWidgetProvider.selectVisibleWindowIndices(2, 1, 3))
        assertEquals(listOf(0, 1, 2), BankQrWidgetProvider.selectVisibleWindowIndices(5, 0, 3))
        assertEquals(listOf(0, 1, 2), BankQrWidgetProvider.selectVisibleWindowIndices(5, 1, 3))
        assertEquals(listOf(1, 2, 3), BankQrWidgetProvider.selectVisibleWindowIndices(5, 2, 3))
        assertEquals(listOf(2, 3, 4), BankQrWidgetProvider.selectVisibleWindowIndices(5, 3, 3))
        assertEquals(listOf(2, 3, 4), BankQrWidgetProvider.selectVisibleWindowIndices(5, 4, 3))
        assertEquals(emptyList<Int>(), BankQrWidgetProvider.selectVisibleWindowIndices(0, 0, 3))
    }

    @Test
    fun widgetInfoDefaultsTo4x1AndAllows1x1Resize() {
        val xmlFile = resolveProjectFile(
            "app/src/main/res/xml/bank_qr_widget_info.xml",
            "src/main/res/xml/bank_qr_widget_info.xml"
        )
        assertTrue("Không tìm thấy bank_qr_widget_info.xml", xmlFile.isFile)
        val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder()
            .parse(xmlFile)
        val root = doc.documentElement

        assertEquals("4", root.getAttributeNS(ANDROID_NS, "targetCellWidth"))
        assertEquals("1", root.getAttributeNS(ANDROID_NS, "targetCellHeight"))
        assertEquals("40dp", root.getAttributeNS(ANDROID_NS, "minHeight"))
        assertEquals("40dp", root.getAttributeNS(ANDROID_NS, "minResizeWidth"))
        assertEquals("40dp", root.getAttributeNS(ANDROID_NS, "minResizeHeight"))
        assertEquals("horizontal|vertical", root.getAttributeNS(ANDROID_NS, "resizeMode"))
        assertEquals("@layout/widget_bank_qr_compact", root.getAttributeNS(ANDROID_NS, "initialLayout"))
    }

    @Test
    fun layout1x1ContainsOnlyQrAndArrowsWithoutLogoStripOrText() {
        val layoutFile = resolveProjectFile(
            "app/src/main/res/layout/widget_bank_qr_1x1.xml",
            "src/main/res/layout/widget_bank_qr_1x1.xml"
        )
        assertTrue("Không tìm thấy widget_bank_qr_1x1.xml", layoutFile.isFile)
        val content = layoutFile.readText()
        assertTrue(content.contains("flQrCodeBox"))
        assertTrue(content.contains("ivQrWidgetCode"))
        assertTrue(content.contains("btnQrPrev"))
        assertTrue(content.contains("btnQrNext"))
        assertFalse(content.contains("llBankLogoStrip"))
        assertFalse(content.contains("tvQrWidgetBankName"))
        assertFalse(content.contains("tvQrWidgetAccount"))
        assertFalse(content.contains("tvQrIndex"))
    }

    private fun resolveProjectFile(vararg candidates: String): File {
        for (path in candidates) {
            val file = File(path)
            if (file.exists()) return file
        }
        return File(candidates.first())
    }
}
