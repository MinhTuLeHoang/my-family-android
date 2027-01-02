package com.minhtu.myfamily.ui.design

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Automated UI & Design System contract tests that fail early in CI whenever a layout
 * or shared component violates the app's consistency and large-font accessibility rules:
 * - No fixed dp heights on buttons, DsInputField, or DsSegmentedToggle.
 * - Every child activity layout must use the shared DsTopBar (uniform typography + X button).
 * - Default allowClear = true on shared text input helpers / DsInputField.
 * - Default showBack = true & showClose = true on DsTopBar.
 * - Calendar widget rows and legend guard against large-font clipping/wrapping.
 */
class DesignSystemContractTest {

    private companion object {
        const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
        const val DS_TOP_BAR_TAG = "com.minhtu.myfamily.ui.design.DsTopBar"
        val FIXED_DP_REGEX = Regex("""^\d+(?:\.\d+)?dp$""")
        val CHILD_ACTIVITY_EXEMPTIONS = setOf("activity_main.xml")
    }

    @Test
    fun noButtonsMayUseFixedDpHeight() {
        val layoutDir = resolveDir("app/src/main/res/layout", "src/main/res/layout")
        val layoutFiles = layoutDir.listFiles { f -> f.isFile && f.extension == "xml" }
            ?.sortedBy { it.name }
            .orEmpty()
        assertFalse("Không tìm thấy layout nào trong ${layoutDir.absolutePath}", layoutFiles.isEmpty())

        val violations = mutableListOf<String>()
        for (file in layoutFiles) {
            val doc = parseXml(file)
            walkElements(doc.documentElement) { el ->
                val tag = el.tagName
                val isButton = (tag.endsWith("Button") && tag != "ImageButton")
                if (isButton) {
                    val height = el.getAttributeNS(ANDROID_NS, "layout_height")
                    if (FIXED_DP_REGEX.matches(height)) {
                        val id = el.getAttributeNS(ANDROID_NS, "id").ifBlank { "(không có id)" }
                        violations.add("${file.name}: <$tag> id=$id đang fix layout_height=\"$height\" (hãy dùng wrap_content + minHeight + maxLines)")
                    }
                }
            }
        }

        assertTrue(
            "Phát hiện button đang fix height cứng:\n- ${violations.joinToString("\n- ")}",
            violations.isEmpty()
        )
    }

    @Test
    fun noFixedHeightOnDsInputFieldOrDsSegmentedToggle() {
        val layoutDir = resolveDir("app/src/main/res/layout", "src/main/res/layout")
        val layoutFiles = layoutDir.listFiles { f -> f.isFile && f.extension == "xml" }
            ?.sortedBy { it.name }
            .orEmpty()

        val guardedTags = setOf(
            "com.minhtu.myfamily.ui.design.DsInputField",
            "com.minhtu.myfamily.ui.design.DsSegmentedToggle"
        )
        val violations = mutableListOf<String>()
        for (file in layoutFiles) {
            val doc = parseXml(file)
            walkElements(doc.documentElement) { el ->
                if (el.tagName in guardedTags) {
                    val height = el.getAttributeNS(ANDROID_NS, "layout_height")
                    if (FIXED_DP_REGEX.matches(height)) {
                        val id = el.getAttributeNS(ANDROID_NS, "id").ifBlank { "(không có id)" }
                        violations.add("${file.name}: <${el.tagName}> id=$id đang fix layout_height=\"$height\"")
                    }
                }
            }
        }

        assertTrue(
            "Phát hiện component nhập liệu/toggle đang fix height cứng:\n- ${violations.joinToString("\n- ")}",
            violations.isEmpty()
        )
    }

    @Test
    fun allChildActivityLayoutsMustUseDsTopBar() {
        val layoutDir = resolveDir("app/src/main/res/layout", "src/main/res/layout")
        val activityLayouts = layoutDir.listFiles { f ->
            f.isFile && f.name.startsWith("activity_") && f.extension == "xml"
        }?.sortedBy { it.name }.orEmpty()
        assertFalse("Không tìm thấy layout activity_*.xml nào", activityLayouts.isEmpty())

        val violations = mutableListOf<String>()
        for (file in activityLayouts) {
            if (file.name in CHILD_ACTIVITY_EXEMPTIONS) continue
            val doc = parseXml(file)
            var foundTopBar = false
            walkElements(doc.documentElement) { el ->
                if (el.tagName == DS_TOP_BAR_TAG) foundTopBar = true
            }
            if (!foundTopBar) {
                violations.add("${file.name}: chưa dùng shared component $DS_TOP_BAR_TAG")
            }
        }

        assertTrue(
            "Phát hiện màn hình con chưa dùng DsTopBar chuẩn:\n- ${violations.joinToString("\n- ")}",
            violations.isEmpty()
        )
    }

    @Test
    fun widgetEventItemMustNotUseFixedHeight() {
        val file = resolveFile(
            "app/src/main/res/layout/widget_calendar_event_item.xml",
            "src/main/res/layout/widget_calendar_event_item.xml"
        )
        assertTrue("Không tìm thấy widget_calendar_event_item.xml", file.isFile)
        val doc = parseXml(file)

        val violations = mutableListOf<String>()
        walkElements(doc.documentElement) { el ->
            val id = el.getAttributeNS(ANDROID_NS, "id")
            val height = el.getAttributeNS(ANDROID_NS, "layout_height")
            if (id.endsWith("ivItemBg") && FIXED_DP_REGEX.matches(height)) {
                violations.add("ivItemBg đang fix layout_height=\"$height\" (phải là match_parent)")
            }
            if (el.tagName == "LinearLayout" && FIXED_DP_REGEX.matches(height)) {
                violations.add("LinearLayout trong widget_calendar_event_item.xml đang fix layout_height=\"$height\" (phải là wrap_content + minHeight)")
            }
        }

        assertTrue(violations.joinToString("\n"), violations.isEmpty())
    }

    @Test
    fun widgetCalendarLegendMustConstrainSingleLine() {
        val file = resolveFile(
            "app/src/main/res/layout/widget_calendar.xml",
            "src/main/res/layout/widget_calendar.xml"
        )
        assertTrue("Không tìm thấy widget_calendar.xml", file.isFile)
        val doc = parseXml(file)

        val requiredIds = setOf("tvLegendLunar", "tvLegendSolar", "tvWidgetSelectedHint")
        val found = mutableMapOf<String, String>()
        walkElements(doc.documentElement) { el ->
            val rawId = el.getAttributeNS(ANDROID_NS, "id")
            val id = rawId.substringAfter('/')
            if (id in requiredIds) {
                found[id] = el.getAttributeNS(ANDROID_NS, "maxLines")
            }
        }

        val violations = mutableListOf<String>()
        for (id in requiredIds) {
            val maxLines = found[id]
            if (maxLines != "1") {
                violations.add("$id phải có android:maxLines=\"1\" để tránh vỡ 3 dòng khi chữ bự (hiện tại: '$maxLines')")
            }
        }
        assertTrue(violations.joinToString("\n"), violations.isEmpty())
    }

    @Test
    fun sharedDesignSystemDefaultsAllowClearAndButtonRules() {
        val designSystemKt = resolveFile(
            "app/src/main/java/com/minhtu/myfamily/ui/design/DesignSystem.kt",
            "src/main/java/com/minhtu/myfamily/ui/design/DesignSystem.kt"
        ).readText()
        val dsInputFieldKt = resolveFile(
            "app/src/main/java/com/minhtu/myfamily/ui/design/DsInputField.kt",
            "src/main/java/com/minhtu/myfamily/ui/design/DsInputField.kt"
        ).readText()
        val dsTopBarKt = resolveFile(
            "app/src/main/java/com/minhtu/myfamily/ui/design/DsTopBar.kt",
            "src/main/java/com/minhtu/myfamily/ui/design/DsTopBar.kt"
        ).readText()

        assertTrue(
            "DesignSystem.kt phải có default allowClear: Boolean = true",
            designSystemKt.contains("allowClear: Boolean = true")
        )
        assertTrue(
            "DesignSystem.kt phải có applyButtonTextRules",
            designSystemKt.contains("fun applyButtonTextRules(")
        )
        assertTrue(
            "DsInputField.kt phải default var allowClear: Boolean = true",
            dsInputFieldKt.contains("var allowClear: Boolean = true")
        )
        assertTrue(
            "DsTopBar.kt phải mặc định showBack = true",
            dsTopBarKt.contains("DsTopBar_showBack, true")
        )
        assertTrue(
            "DsTopBar.kt phải mặc định showClose = true",
            dsTopBarKt.contains("DsTopBar_showClose, true")
        )
    }

    private fun resolveFile(vararg candidates: String): File {
        for (path in candidates) {
            val f = File(path)
            if (f.exists()) return f
        }
        return File(candidates.first())
    }

    private fun resolveDir(vararg candidates: String): File = resolveFile(*candidates)

    private fun parseXml(file: File): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        return factory.newDocumentBuilder().parse(file)
    }

    private fun walkElements(element: Element, visitor: (Element) -> Unit) {
        visitor(element)
        val children = element.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node is Element) {
                walkElements(node, visitor)
            }
        }
    }
}
