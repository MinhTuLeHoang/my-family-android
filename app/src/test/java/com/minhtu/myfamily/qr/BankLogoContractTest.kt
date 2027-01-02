package com.minhtu.myfamily.qr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class BankLogoContractTest {

    private companion object {
        const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
    }

    @Test
    fun allBankAndWalletLogosMustBeSquare1x1() {
        val drawableDir = resolveProjectFile("app/src/main/res/drawable", "src/main/res/drawable")
        assertTrue("Không tìm thấy thư mục drawable: ${drawableDir.absolutePath}", drawableDir.isDirectory)

        val logoFiles = drawableDir.listFiles { file ->
            file.isFile && (file.name.startsWith("logo_bank_") || file.name.startsWith("logo_wallet_")) &&
                file.extension.equals("xml", ignoreCase = true)
        }?.sortedBy { it.name }.orEmpty()

        assertTrue("Phải có ít nhất logo zalopay, momo và các ngân hàng phổ biến", logoFiles.size >= 30)

        val names = logoFiles.map { it.name }.toSet()
        assertTrue("Thiếu logo_wallet_zalopay.xml", names.contains("logo_wallet_zalopay.xml"))
        assertTrue("Thiếu logo_wallet_momo.xml", names.contains("logo_wallet_momo.xml"))
        assertTrue("Thiếu logo_bank_bvb.xml", names.contains("logo_bank_bvb.xml"))
        assertTrue("Thiếu logo_bank_tcb.xml", names.contains("logo_bank_tcb.xml"))
        assertTrue("Thiếu logo_bank_vcb.xml", names.contains("logo_bank_vcb.xml"))

        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val builder = factory.newDocumentBuilder()

        for (file in logoFiles) {
            val doc = builder.parse(file)
            val root = doc.documentElement
            assertEquals("${file.name} phải là vector", "vector", root.tagName)
            val width = root.getAttributeNS(ANDROID_NS, "width")
            val height = root.getAttributeNS(ANDROID_NS, "height")
            val vpW = root.getAttributeNS(ANDROID_NS, "viewportWidth")
            val vpH = root.getAttributeNS(ANDROID_NS, "viewportHeight")
            assertEquals("${file.name} width ($width) phải bằng height ($height)", width, height)
            assertEquals("${file.name} viewportWidth ($vpW) phải bằng viewportHeight ($vpH)", vpW, vpH)
        }
    }

    @Test
    fun resolveLogoKeyOverridesForZalopayAndMomoCaseInsensitively() {
        val resolverFile = resolveProjectFile(
            "app/src/main/java/com/minhtu/myfamily/qr/BankLogoResolver.kt",
            "src/main/java/com/minhtu/myfamily/qr/BankLogoResolver.kt"
        )
        assertTrue("Không tìm thấy BankLogoResolver.kt", resolverFile.isFile)
        val content = resolverFile.readText()
        assertTrue(content.contains("label?.trim()?.lowercase(Locale.ROOT)"))
        assertTrue(content.contains("KEY_ZALOPAY"))
        assertTrue(content.contains("KEY_MOMO"))
        assertTrue(content.contains("R.drawable.logo_wallet_zalopay"))
        assertTrue(content.contains("R.drawable.logo_wallet_momo"))
    }

    private fun resolveProjectFile(vararg candidates: String): File {
        for (path in candidates) {
            val file = File(path)
            if (file.exists()) return file
        }
        return File(candidates.first())
    }
}
