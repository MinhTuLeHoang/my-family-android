package com.minhtu.myfamily.model

import android.content.Context
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import com.minhtu.myfamily.R
import com.minhtu.myfamily.config.JsoncUtils
import org.json.JSONObject

data class FeatureItem(
    val id: String,
    val title: String,
    val subtitle: String,
    @DrawableRes val iconRes: Int,
    @ColorRes val iconBgColorRes: Int,
    @ColorRes val iconTintColorRes: Int,
    val keywords: List<String> = emptyList()
)

data class RawFeatureConfig(
    val id: String,
    val title: String,
    val subtitle: String,
    val iconName: String,
    val iconBgColorName: String,
    val iconTintColorName: String,
    val keywords: List<String>
)

/**
 * Loads the Home menu catalog and search keywords from
 * `app/src/main/assets/config/menu_items_config.jsonc`.
 */
object FeatureCatalog {
    const val ID_BILL_SPLIT = "bill_split"
    const val ID_TCB_SUMMARY = "tcb_summary"
    const val ID_STORAGE_MANAGER = "storage_manager"
    const val ID_CALENDAR = "calendar"
    const val ID_BANK_QR = "bank_qr"
    const val DEFAULT_ASSET_PATH = "config/menu_items_config.jsonc"

    fun load(context: Context, assetPath: String = DEFAULT_ASSET_PATH): List<FeatureItem> {
        val json = context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val res = context.resources
        val pkg = context.packageName
        return parseJson(json).map { raw ->
            val iconId = res.getIdentifier(raw.iconName, "drawable", pkg)
                .takeIf { it != 0 } ?: R.drawable.ic_wallet
            val bgId = res.getIdentifier(raw.iconBgColorName, "color", pkg)
                .takeIf { it != 0 } ?: R.color.tile_rose_bg
            val tintId = res.getIdentifier(raw.iconTintColorName, "color", pkg)
                .takeIf { it != 0 } ?: R.color.tile_rose_fg
            FeatureItem(
                id = raw.id,
                title = raw.title,
                subtitle = raw.subtitle,
                iconRes = iconId,
                iconBgColorRes = bgId,
                iconTintColorRes = tintId,
                keywords = raw.keywords
            )
        }
    }

    fun parseJson(jsonString: String): List<RawFeatureConfig> {
        val root = JSONObject(JsoncUtils.stripComments(jsonString))
        val arr = root.optJSONArray("features") ?: return emptyList()
        val result = ArrayList<RawFeatureConfig>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val kwArr = obj.optJSONArray("keywords")
            val keywords = if (kwArr != null) {
                List(kwArr.length()) { idx -> kwArr.getString(idx) }
            } else {
                emptyList()
            }
            result.add(
                RawFeatureConfig(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    subtitle = obj.optString("subtitle", ""),
                    iconName = obj.optString("icon", "ic_wallet"),
                    iconBgColorName = obj.optString("iconBgColor", "tile_rose_bg"),
                    iconTintColorName = obj.optString("iconTintColor", "tile_rose_fg"),
                    keywords = keywords
                )
            )
        }
        return result
    }
}
