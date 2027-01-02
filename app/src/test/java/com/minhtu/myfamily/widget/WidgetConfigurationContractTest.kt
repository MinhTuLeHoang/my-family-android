package com.minhtu.myfamily.widget

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class WidgetConfigurationContractTest {

    private companion object {
        const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
        const val ACTION_APPWIDGET_CONFIGURE = "android.appwidget.action.APPWIDGET_CONFIGURE"
        const val DEFAULT_NAMESPACE = "com.minhtu.myfamily"
    }

    @Test
    fun allAppWidgetsMustDeclareReconfigurableSettingsAndPreview() {
        val xmlDir = resolveProjectFile("app/src/main/res/xml", "src/main/res/xml")
        val manifestFile = resolveProjectFile("app/src/main/AndroidManifest.xml", "src/main/AndroidManifest.xml")

        assertTrue("Không tìm thấy thư mục res/xml: ${xmlDir.absolutePath}", xmlDir.isDirectory)
        assertTrue("Không tìm thấy AndroidManifest.xml: ${manifestFile.absolutePath}", manifestFile.isFile)

        val manifestDoc = parseXml(manifestFile)
        val manifestPackage = manifestDoc.documentElement.getAttribute("package")
            .takeIf { it.isNotBlank() }
            ?: DEFAULT_NAMESPACE

        val activitiesByFqcn = collectManifestActivities(manifestDoc, manifestPackage)

        val widgetXmlFiles = xmlDir.listFiles { file ->
            file.isFile && file.extension.equals("xml", ignoreCase = true)
        }?.sortedBy { it.name }.orEmpty().filter { file ->
            parseXml(file).documentElement.tagName == "appwidget-provider"
        }

        assertFalse("Không tìm thấy file appwidget-provider nào trong ${xmlDir.absolutePath}", widgetXmlFiles.isEmpty())

        val violations = mutableListOf<String>()

        for (widgetFile in widgetXmlFiles) {
            val root = parseXml(widgetFile).documentElement
            val name = widgetFile.name

            val configureClass = root.getAttributeNS(ANDROID_NS, "configure").trim()
            if (configureClass.isEmpty()) {
                violations.add("$name: thiếu android:configure (màn hình cài đặt widget)")
            } else {
                val normalizedFqcn = normalizeClassName(configureClass, manifestPackage)
                val activity = activitiesByFqcn[normalizedFqcn]
                if (activity == null) {
                    violations.add("$name: activity cấu hình '$normalizedFqcn' chưa được khai báo trong AndroidManifest.xml")
                } else {
                    val exported = activity.getAttributeNS(ANDROID_NS, "exported")
                    if (exported != "true") {
                        violations.add("$name: '$normalizedFqcn' phải có android:exported=\"true\"")
                    }
                    if (!hasConfigureIntentFilter(activity)) {
                        violations.add("$name: '$normalizedFqcn' thiếu intent-filter $ACTION_APPWIDGET_CONFIGURE")
                    }
                }
            }

            val widgetFeatures = root.getAttributeNS(ANDROID_NS, "widgetFeatures")
                .split('|')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()

            if (!widgetFeatures.contains("reconfigurable")) {
                violations.add("$name: android:widgetFeatures phải chứa 'reconfigurable'")
            }
            if (!widgetFeatures.contains("configuration_optional")) {
                violations.add("$name: android:widgetFeatures phải chứa 'configuration_optional'")
            }

            val previewLayout = root.getAttributeNS(ANDROID_NS, "previewLayout").trim()
            val previewImage = root.getAttributeNS(ANDROID_NS, "previewImage").trim()
            if (previewLayout.isEmpty() && previewImage.isEmpty()) {
                violations.add("$name: thiếu android:previewLayout hoặc android:previewImage")
            }
        }

        assertTrue(
            "Phát hiện widget thiếu cấu hình cài đặt/preview:\n- ${violations.joinToString("\n- ")}",
            violations.isEmpty()
        )
    }

    private fun resolveProjectFile(vararg candidates: String): File {
        for (path in candidates) {
            val file = File(path)
            if (file.exists()) return file
        }
        return File(candidates.first())
    }

    private fun parseXml(file: File): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        val doc = factory.newDocumentBuilder().parse(file)
        assertNotNull("Không thể đọc XML: ${file.absolutePath}", doc.documentElement)
        return doc
    }

    private fun collectManifestActivities(manifestDoc: Document, manifestPackage: String): Map<String, Element> {
        val nodes = manifestDoc.getElementsByTagName("activity")
        val map = mutableMapOf<String, Element>()
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as? Element ?: continue
            val rawName = element.getAttributeNS(ANDROID_NS, "name").trim()
            if (rawName.isNotEmpty()) {
                map[normalizeClassName(rawName, manifestPackage)] = element
            }
        }
        return map
    }

    private fun normalizeClassName(name: String, packageName: String): String {
        return when {
            name.startsWith(".") -> packageName + name
            !name.contains(".") -> "$packageName.$name"
            else -> name
        }
    }

    private fun hasConfigureIntentFilter(activity: Element): Boolean {
        val filters = activity.getElementsByTagName("intent-filter")
        for (i in 0 until filters.length) {
            val filter = filters.item(i) as? Element ?: continue
            val actions = filter.getElementsByTagName("action")
            for (j in 0 until actions.length) {
                val action = actions.item(j) as? Element ?: continue
                if (action.getAttributeNS(ANDROID_NS, "name") == ACTION_APPWIDGET_CONFIGURE) {
                    return true
                }
            }
        }
        return false
    }
}
