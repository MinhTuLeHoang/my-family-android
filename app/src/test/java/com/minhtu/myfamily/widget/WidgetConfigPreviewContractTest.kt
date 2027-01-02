package com.minhtu.myfamily.widget

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class WidgetConfigPreviewContractTest {

    private companion object {
        const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
        const val DEFAULT_NAMESPACE = "com.minhtu.myfamily"
        val LAYOUT_REF_REGEX = Regex("""R\.layout\.(\w+)""")
        val ID_REF_REGEX = Regex("""R\.id\.(\w+)""")
        val XML_ID_REGEX = Regex("""android:id="@\+id/(\w+)"""")
        val REMOTE_VIEWS_APPLY_REGEX = Regex("""remoteViews\s*\.apply\s*\(""")
        val PREVIEW_HEIGHT_REGEX = Regex("""override\s+val\s+previewHeightDp\s*:\s*Int\s*=\s*(\d+)""")
    }

    @Test
    fun allWidgetConfigActivitiesMustAvoidRemoteViewsApplyAndSilentSwallow() {
        val javaDir = resolveProjectFile("app/src/main/java", "src/main/java")
        val configFiles = findConfigActivityFiles(javaDir)
        assertFalse("Không tìm thấy file *ConfigActivity.kt nào", configFiles.isEmpty())

        val violations = mutableListOf<String>()
        for (file in configFiles) {
            val content = file.readText()
            if (REMOTE_VIEWS_APPLY_REGEX.containsMatchIn(content)) {
                violations.add("${file.name}: không được dùng remoteViews.apply() trong màn hình cài đặt (dễ lỗi im lặng và mất preview)")
            }
            if (content.contains("buildPreviewRemoteViews")) {
                violations.add("${file.name}: không được dùng buildPreviewRemoteViews; hãy inflate layout thật bằng inflatePreviewView")
            }
            if (file.name == "BaseSimpleWidgetConfigActivity.kt" &&
                Regex("""runCatching\s*\{[^}]*inflatePreviewView""", setOf(RegexOption.DOT_MATCHES_ALL))
                    .containsMatchIn(content)
            ) {
                violations.add("${file.name}: không được bọc inflatePreviewView trong runCatching (nuốt lỗi làm mất preview)")
            }
        }

        assertTrue(
            "Phát hiện lỗi rendering preview trong màn hình cài đặt widget:\n- ${violations.joinToString("\n- ")}",
            violations.isEmpty()
        )
    }

    @Test
    fun allWidgetConfigActivitiesMustInflateExistingLayoutsAndValidIds() {
        val javaDir = resolveProjectFile("app/src/main/java", "src/main/java")
        val layoutDir = resolveProjectFile("app/src/main/res/layout", "src/main/res/layout")
        val configFiles = findConfigActivityFiles(javaDir)
            .filterNot { it.readText().contains("abstract class ") }

        assertFalse("Không tìm thấy ConfigActivity cụ thể nào", configFiles.isEmpty())

        val violations = mutableListOf<String>()
        for (file in configFiles) {
            val content = file.readText()
            if (!content.contains("layoutInflater.inflate(R.layout.")) {
                violations.add("${file.name}: thiếu layoutInflater.inflate(R.layout. ...) để dựng preview trực tiếp")
                continue
            }

            val layouts = LAYOUT_REF_REGEX.findAll(content).map { it.groupValues[1] }.toSet()
            if (layouts.isEmpty()) {
                violations.add("${file.name}: không tham chiếu layout nào")
                continue
            }

            val availableIds = mutableSetOf<String>()
            for (layoutName in layouts) {
                val xmlFile = File(layoutDir, "$layoutName.xml")
                if (!xmlFile.isFile) {
                    violations.add("${file.name}: tham chiếu R.layout.$layoutName nhưng file ${xmlFile.name} không tồn tại")
                } else {
                    XML_ID_REGEX.findAll(xmlFile.readText()).forEach { match ->
                        availableIds.add(match.groupValues[1])
                    }
                }
            }

            val referencedIds = ID_REF_REGEX.findAll(content).map { it.groupValues[1] }.toSet()
            val missingIds = referencedIds - availableIds
            if (missingIds.isNotEmpty()) {
                violations.add("${file.name}: thiếu ID trong layout XML: ${missingIds.sorted().joinToString(", ")}")
            }
        }

        assertTrue(
            "Phát hiện layout/ID không khớp trong màn hình cài đặt widget:\n- ${violations.joinToString("\n- ")}",
            violations.isEmpty()
        )
    }

    @Test
    fun baseSimpleWidgetConfigSubclassesMustDeclareExplicitPreviewHeight() {
        val javaDir = resolveProjectFile("app/src/main/java", "src/main/java")
        val baseFile = File(javaDir, "com/minhtu/myfamily/ui/widget/BaseSimpleWidgetConfigActivity.kt")
        assertTrue("Không tìm thấy BaseSimpleWidgetConfigActivity.kt", baseFile.isFile)
        val baseContent = baseFile.readText()
        assertTrue(
            "BaseSimpleWidgetConfigActivity phải gán chiều cao tường minh từ previewHeightDp cho flWidgetPreviewHost",
            baseContent.contains("flWidgetPreviewHost.layoutParams") && baseContent.contains("previewHeightDp")
        )

        val subclasses = findConfigActivityFiles(javaDir).filter { file ->
            file.name != baseFile.name && file.readText().contains(": BaseSimpleWidgetConfigActivity()")
        }
        assertFalse("Phải có ít nhất 1 subclass của BaseSimpleWidgetConfigActivity", subclasses.isEmpty())

        val violations = mutableListOf<String>()
        for (file in subclasses) {
            val content = file.readText()
            val match = PREVIEW_HEIGHT_REGEX.find(content)
            if (match == null) {
                violations.add("${file.name}: cần khai báo 'override val previewHeightDp: Int = <số>' để khung xem trước không bị bẹp")
            } else {
                val heightDp = match.groupValues[1].toIntOrNull() ?: 0
                if (heightDp < 80) {
                    violations.add("${file.name}: previewHeightDp=$heightDp quá nhỏ (tối thiểu 80dp)")
                }
            }
            if (!content.contains("override fun inflatePreviewView(")) {
                violations.add("${file.name}: phải override inflatePreviewView(...) để dựng preview trực tiếp")
            }
        }

        assertTrue(
            "Phát hiện subclass cài đặt widget thiếu cấu hình chiều cao/preview:\n- ${violations.joinToString("\n- ")}",
            violations.isEmpty()
        )
    }

    @Test
    fun everyAppWidgetConfigureActivitySourceMustExistAndInflateRealPreview() {
        val xmlDir = resolveProjectFile("app/src/main/res/xml", "src/main/res/xml")
        val javaDir = resolveProjectFile("app/src/main/java", "src/main/java")
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val builder = factory.newDocumentBuilder()

        val widgetFiles = xmlDir.listFiles { file ->
            file.isFile && file.extension.equals("xml", ignoreCase = true)
        }?.filter { builder.parse(it).documentElement.tagName == "appwidget-provider" }.orEmpty()

        assertFalse("Không tìm thấy file appwidget-provider nào", widgetFiles.isEmpty())

        val violations = mutableListOf<String>()
        for (widgetFile in widgetFiles) {
            val root = builder.parse(widgetFile).documentElement
            val configureClass = root.getAttributeNS(ANDROID_NS, "configure").trim()
            if (configureClass.isEmpty()) {
                violations.add("${widgetFile.name}: thiếu android:configure")
                continue
            }
            val fqcn = when {
                configureClass.startsWith(".") -> DEFAULT_NAMESPACE + configureClass
                !configureClass.contains(".") -> "$DEFAULT_NAMESPACE.$configureClass"
                else -> configureClass
            }
            val sourceFile = File(javaDir, fqcn.replace('.', '/') + ".kt")
            if (!sourceFile.isFile) {
                violations.add("${widgetFile.name}: không tìm thấy file source cho $fqcn (${sourceFile.path})")
                continue
            }
            val content = sourceFile.readText()
            if (!content.contains("layoutInflater.inflate(R.layout.")) {
                violations.add("${widgetFile.name}: ${sourceFile.name} phải dùng layoutInflater.inflate(R.layout. ...) cho xem trước trực tiếp")
            }
            if (REMOTE_VIEWS_APPLY_REGEX.containsMatchIn(content)) {
                violations.add("${widgetFile.name}: ${sourceFile.name} không được gọi remoteViews.apply()")
            }
        }

        assertTrue(
            "Phát hiện widget thiếu màn hình cài đặt có preview hợp lệ:\n- ${violations.joinToString("\n- ")}",
            violations.isEmpty()
        )
    }

    private fun findConfigActivityFiles(javaDir: File): List<File> {
        return javaDir.walkTopDown()
            .filter { it.isFile && it.name.endsWith("ConfigActivity.kt") }
            .sortedBy { it.name }
            .toList()
    }

    private fun resolveProjectFile(vararg candidates: String): File {
        for (path in candidates) {
            val file = File(path)
            if (file.exists()) return file
        }
        return File(candidates.first())
    }
}
