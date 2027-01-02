package com.minhtu.myfamily.qr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class BankLogoContractTest {

    private companion object {
        const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
    }

    @Test
    fun allBankAndWalletLogosMustBeSquare1x1() {
        val resDir = resolveProjectFile("app/src/main/res", "src/main/res")
        assertTrue("Không tìm thấy thư mục res: ${resDir.absolutePath}", resDir.isDirectory)

        val drawableDirs = resDir.listFiles { file ->
            file.isDirectory && file.name.startsWith("drawable")
        }.orEmpty()

        val logoFiles = drawableDirs.flatMap { dir ->
            dir.listFiles { file ->
                file.isFile &&
                    (file.name.startsWith("logo_bank_") || file.name.startsWith("logo_wallet_")) &&
                    (file.extension.equals("xml", ignoreCase = true) ||
                        file.extension.equals("png", ignoreCase = true))
            }.orEmpty().toList()
        }.sortedBy { it.name }

        assertTrue("Phải có ít nhất logo zalopay, momo và các ngân hàng phổ biến", logoFiles.size >= 30)

        val baseNames = logoFiles.map { it.nameWithoutExtension }.toSet()
        assertTrue("Thiếu logo_wallet_zalopay", baseNames.contains("logo_wallet_zalopay"))
        assertTrue("Thiếu logo_wallet_momo", baseNames.contains("logo_wallet_momo"))
        assertTrue("Thiếu logo_bank_bvb", baseNames.contains("logo_bank_bvb"))
        assertTrue("Thiếu logo_bank_tcb", baseNames.contains("logo_bank_tcb"))
        assertTrue("Thiếu logo_bank_vcb", baseNames.contains("logo_bank_vcb"))

        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val builder = factory.newDocumentBuilder()

        for (file in logoFiles) {
            if (file.extension.equals("xml", ignoreCase = true)) {
                val doc = builder.parse(file)
                val root = doc.documentElement
                assertEquals("${file.name} phải là vector", "vector", root.tagName)
                val width = root.getAttributeNS(ANDROID_NS, "width")
                val height = root.getAttributeNS(ANDROID_NS, "height")
                val vpW = root.getAttributeNS(ANDROID_NS, "viewportWidth")
                val vpH = root.getAttributeNS(ANDROID_NS, "viewportHeight")
                assertEquals("${file.name} width ($width) phải bằng height ($height)", width, height)
                assertEquals("${file.name} viewportWidth ($vpW) phải bằng viewportHeight ($vpH)", vpW, vpH)
            } else {
                val dimensions = readPngDimensions(file)
                assertTrue("${file.name} không đọc được ảnh PNG", dimensions != null)
                val (width, height) = dimensions!!
                assertEquals(
                    "${file.name} width ($width) phải bằng height ($height)",
                    width,
                    height
                )
            }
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

    private fun readPngDimensions(file: File): Pair<Int, Int>? {
        val bytes = file.inputStream().use { input ->
            val buf = ByteArray(24)
            var offset = 0
            while (offset < buf.size) {
                val read = input.read(buf, offset, buf.size - offset)
                if (read <= 0) return null
                offset += read
            }
            buf
        }
        val pngSignature = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47,
            0x0D, 0x0A, 0x1A, 0x0A
        )
        for (i in pngSignature.indices) {
            if (bytes[i] != pngSignature[i]) return null
        }
        val chunkType = String(bytes, 12, 4, Charsets.US_ASCII)
        if (chunkType != "IHDR") return null
        val dis = DataInputStream(ByteArrayInputStream(bytes, 16, 8))
        val width = dis.readInt()
        val height = dis.readInt()
        return if (width > 0 && height > 0) width to height else null
    }

    private fun resolveProjectFile(vararg candidates: String): File {
        for (path in candidates) {
            val file = File(path)
            if (file.exists()) return file
        }
        return File(candidates.first())
    }
}
