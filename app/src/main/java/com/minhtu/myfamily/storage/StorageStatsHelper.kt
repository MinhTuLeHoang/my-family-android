package com.minhtu.myfamily.storage

import android.content.Context
import androidx.annotation.ColorRes
import com.minhtu.myfamily.R
import com.minhtu.myfamily.bill.BillDbHelper
import com.minhtu.myfamily.bill.BillImageStorage
import com.minhtu.myfamily.calendar.CalendarEventDbHelper
import com.minhtu.myfamily.calendar.EventReminderScheduler
import com.minhtu.myfamily.tcb.TcbDbHelper
import java.io.File
import java.util.Locale

data class AppStorageStats(
    val imageBytes: Long,
    val otherDataBytes: Long
) {
    val totalBytes: Long get() = imageBytes + otherDataBytes

    val imagePercent: Float
        get() = if (totalBytes <= 0L) 0f else (imageBytes.toFloat() / totalBytes.toFloat()) * 100f

    val otherPercent: Float
        get() = if (totalBytes <= 0L) 0f else (otherDataBytes.toFloat() / totalBytes.toFloat()) * 100f
}

data class StorageItemEntry(
    val id: String,
    val label: String,
    val detail: String,
    val bytes: Long,
    val deletable: Boolean
)

data class FeatureStorageGroup(
    val id: String,
    val name: String,
    @ColorRes val colorRes: Int,
    val items: List<StorageItemEntry>
) {
    val totalBytes: Long get() = items.sumOf { it.bytes }
    val deletableBytes: Long get() = items.filter { it.deletable }.sumOf { it.bytes }
    val protectedBytes: Long get() = items.filterNot { it.deletable }.sumOf { it.bytes }
}

data class DetailedStorageReport(
    val groups: List<FeatureStorageGroup>,
    val totalBytes: Long,
    val totalDeletableBytes: Long,
    val totalProtectedBytes: Long,
    val totalItemCount: Int
)

object StorageStatsHelper {

    const val GROUP_BILL = "feature_bill"
    const val GROUP_TCB = "feature_tcb"
    const val GROUP_CALENDAR = "feature_calendar"
    const val GROUP_CACHE = "feature_cache"
    const val GROUP_SYSTEM = "feature_system"

    const val ITEM_BILL_IMAGES = "bill_images"
    const val ITEM_BILL_DB = "bill_db"
    const val ITEM_TCB_DB = "tcb_db"
    const val ITEM_TCB_PREFS = "tcb_prefs"
    const val ITEM_CALENDAR_DB = "calendar_db"
    const val ITEM_CACHE_FILES = "cache_files"
    const val ITEM_SYSTEM_PREFS = "system_prefs"

    fun calculate(context: Context): AppStorageStats {
        val imagesDir = BillImageStorage.getImagesDir(context)
        val imageBytes = folderSize(imagesDir)

        val dataDir = File(context.applicationInfo.dataDir)
        val dbBytes = folderSize(File(dataDir, "databases"))
        val prefsBytes = folderSize(File(dataDir, "shared_prefs"))
        val cacheBytes = folderSize(context.cacheDir)
        val otherFilesBytes = context.filesDir.listFiles()
            ?.filter { it.absolutePath != imagesDir.absolutePath }
            ?.sumOf { folderSize(it) }
            ?: 0L

        val otherDataBytes = dbBytes + prefsBytes + cacheBytes + otherFilesBytes
        return AppStorageStats(
            imageBytes = imageBytes,
            otherDataBytes = otherDataBytes
        )
    }

    fun analyzeByFeature(context: Context): DetailedStorageReport {
        val dataDir = File(context.applicationInfo.dataDir)
        val dbDir = File(dataDir, "databases")
        val prefsDir = File(dataDir, "shared_prefs")

        // 1. Chia tiền nhóm
        val billImagesDir = BillImageStorage.getImagesDir(context)
        val billImagesBytes = folderSize(billImagesDir)
        val billDbBytes = dbFilesSize(dbDir, "my_sister_app.db")

        val billGroup = FeatureStorageGroup(
            id = GROUP_BILL,
            name = "Chia tiền nhóm",
            colorRes = R.color.tile_rose_fg,
            items = listOf(
                StorageItemEntry(
                    id = ITEM_BILL_IMAGES,
                    label = "Ảnh đính kèm hóa đơn",
                    detail = "Thư mục lưu bản sao ảnh hóa đơn",
                    bytes = billImagesBytes,
                    deletable = true
                ),
                StorageItemEntry(
                    id = ITEM_BILL_DB,
                    label = "Cơ sở dữ liệu hóa đơn",
                    detail = "Hóa đơn, nhãn và danh sách người quen",
                    bytes = billDbBytes,
                    deletable = true
                )
            )
        )

        // 2. Tổng kết tiền TCB
        val tcbDbBytes = dbFilesSize(dbDir, "tcb_transactions.db")
        val tcbPrefsFile = File(prefsDir, "tcb_prefs.xml")
        val tcbPrefsBytes = if (tcbPrefsFile.exists()) tcbPrefsFile.length() else 0L

        val tcbGroup = FeatureStorageGroup(
            id = GROUP_TCB,
            name = "Tổng kết tiền TCB",
            colorRes = R.color.tile_mint_fg,
            items = listOf(
                StorageItemEntry(
                    id = ITEM_TCB_DB,
                    label = "Lịch sử giao dịch TCB",
                    detail = "Dữ liệu biến động số dư đã ghi nhận",
                    bytes = tcbDbBytes,
                    deletable = true
                ),
                StorageItemEntry(
                    id = ITEM_TCB_PREFS,
                    label = "Cấu hình ứng dụng theo dõi",
                    detail = "Tên và mã ứng dụng ngân hàng đã chọn",
                    bytes = tcbPrefsBytes,
                    deletable = true
                )
            )
        )

        // 3. Lịch âm dương
        val calendarDbBytes = dbFilesSize(dbDir, CalendarEventDbHelper.DB_NAME)
        val calendarGroup = FeatureStorageGroup(
            id = GROUP_CALENDAR,
            name = "Lịch âm dương",
            colorRes = R.color.tile_amber_fg,
            items = listOf(
                StorageItemEntry(
                    id = ITEM_CALENDAR_DB,
                    label = "Sự kiện & nhắc nhở lịch",
                    detail = "Dữ liệu ngày giỗ, sinh nhật và lịch nhắc",
                    bytes = calendarDbBytes,
                    deletable = true
                )
            )
        )

        // 4. Bộ nhớ đệm & tệp tạm
        val cacheBytes = folderSize(context.cacheDir) +
            (context.externalCacheDir?.let { folderSize(it) } ?: 0L)
        val otherFilesBytes = context.filesDir.listFiles()
            ?.filter { it.absolutePath != billImagesDir.absolutePath }
            ?.sumOf { folderSize(it) }
            ?: 0L

        val cacheGroup = FeatureStorageGroup(
            id = GROUP_CACHE,
            name = "Bộ nhớ đệm & tệp tạm",
            colorRes = R.color.tile_sky_fg,
            items = listOf(
                StorageItemEntry(
                    id = ITEM_CACHE_FILES,
                    label = "PDF tạm, ảnh chụp & gói cập nhật",
                    detail = "Dữ liệu tạm có thể xóa an toàn",
                    bytes = cacheBytes + otherFilesBytes,
                    deletable = true
                )
            )
        )

        // 5. Thiết lập hệ thống (được bảo vệ)
        val systemPrefsBytes = prefsDir.listFiles()
            ?.filter { it.name != "tcb_prefs.xml" }
            ?.sumOf { it.length() }
            ?: 0L

        val systemGroup = FeatureStorageGroup(
            id = GROUP_SYSTEM,
            name = "Thiết lập ứng dụng",
            colorRes = R.color.tile_lavender_fg,
            items = listOf(
                StorageItemEntry(
                    id = ITEM_SYSTEM_PREFS,
                    label = "Giao diện & tùy chọn cá nhân",
                    detail = "Dữ liệu hệ thống được bảo vệ",
                    bytes = systemPrefsBytes,
                    deletable = false
                )
            )
        )

        val groups = listOf(billGroup, tcbGroup, calendarGroup, cacheGroup, systemGroup)
            .map { group ->
                group.copy(items = group.items.sortedByDescending { it.bytes })
            }
            .sortedByDescending { it.totalBytes }
        val totalBytes = groups.sumOf { it.totalBytes }
        val totalDeletable = groups.sumOf { it.deletableBytes }
        val totalProtected = groups.sumOf { it.protectedBytes }
        val itemCount = groups.sumOf { g -> g.items.count { it.bytes > 0L } }

        return DetailedStorageReport(
            groups = groups,
            totalBytes = totalBytes,
            totalDeletableBytes = totalDeletable,
            totalProtectedBytes = totalProtected,
            totalItemCount = itemCount
        )
    }

    fun deleteItem(context: Context, itemId: String): Boolean {
        return runCatching {
            when (itemId) {
                ITEM_BILL_IMAGES -> {
                    val dir = BillImageStorage.getImagesDir(context)
                    deleteChildren(dir)
                    true
                }
                ITEM_BILL_DB -> {
                    val db = BillDbHelper.getInstance(context).writableDatabase
                    db.beginTransaction()
                    try {
                        db.delete("bills", null, null)
                        db.delete("bill_people", null, null)
                        db.setTransactionSuccessful()
                    } finally {
                        db.endTransaction()
                    }
                    runCatching { db.execSQL("VACUUM") }
                    true
                }
                ITEM_TCB_DB -> {
                    val tcbHelper = TcbDbHelper.getInstance(context)
                    tcbHelper.deleteAll()
                    runCatching { tcbHelper.writableDatabase.execSQL("VACUUM") }
                    true
                }
                ITEM_TCB_PREFS -> {
                    context.getSharedPreferences("tcb_prefs", Context.MODE_PRIVATE)
                        .edit()
                        .clear()
                        .commit()
                }
                ITEM_CALENDAR_DB -> {
                    EventReminderScheduler.cancelAll(context)
                    val calendarHelper = CalendarEventDbHelper.getInstance(context)
                    calendarHelper.deleteAll()
                    runCatching { calendarHelper.writableDatabase.execSQL("VACUUM") }
                    com.minhtu.myfamily.calendar.widget.CalendarWidgetProvider.refreshAll(context)
                    true
                }
                ITEM_CACHE_FILES -> {
                    deleteChildren(context.cacheDir)
                    context.externalCacheDir?.let { deleteChildren(it) }
                    val imagesPath = BillImageStorage.getImagesDir(context).absolutePath
                    context.filesDir.listFiles()
                        ?.filter { it.absolutePath != imagesPath }
                        ?.forEach { deleteRecursively(it) }
                    true
                }
                else -> false
            }
        }.getOrDefault(false)
    }

    fun deleteFeature(context: Context, groupId: String): Boolean {
        val group = analyzeByFeature(context).groups.firstOrNull { it.id == groupId } ?: return false
        var allOk = true
        group.items.filter { it.deletable }.forEach { item ->
            if (!deleteItem(context, item.id)) allOk = false
        }
        return allOk
    }

    fun clearAllDeletable(context: Context): Int {
        val report = analyzeByFeature(context)
        var cleared = 0
        report.groups.forEach { group ->
            group.items.filter { it.deletable && it.bytes > 0L }.forEach { item ->
                if (deleteItem(context, item.id)) cleared++
            }
        }
        return cleared
    }

    fun formatSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatPercent(part: Long, total: Long): String {
        if (total <= 0L) return "0%"
        val pct = (part.toDouble() / total.toDouble()) * 100.0
        return if (pct > 0.0 && pct < 0.1) "<0.1%" else String.format(Locale.US, "%.1f%%", pct)
    }

    private fun dbFilesSize(dbDir: File, baseName: String): Long {
        if (!dbDir.exists()) return 0L
        return dbDir.listFiles()
            ?.filter { it.name.startsWith(baseName) }
            ?.sumOf { it.length() }
            ?: 0L
    }

    private fun folderSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { folderSize(it) } ?: 0L
    }

    private fun deleteChildren(dir: File) {
        if (!dir.exists()) return
        dir.listFiles()?.forEach { deleteRecursively(it) }
    }

    private fun deleteRecursively(file: File) {
        if (file.isDirectory) {
            file.listFiles()?.forEach { deleteRecursively(it) }
        }
        runCatching { file.delete() }
    }
}
