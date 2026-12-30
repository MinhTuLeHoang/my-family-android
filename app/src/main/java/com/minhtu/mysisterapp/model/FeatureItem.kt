package com.minhtu.mysisterapp.model

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import com.minhtu.mysisterapp.R

data class FeatureItem(
    val id: String,
    val title: String,
    val subtitle: String,
    @DrawableRes val iconRes: Int,
    @ColorRes val iconBgColorRes: Int,
    @ColorRes val iconTintColorRes: Int,
    val keywords: List<String> = emptyList()
)

object FeatureCatalog {
    const val ID_BILL_SPLIT = "bill_split"

    val defaultItems: List<FeatureItem> = listOf(
        FeatureItem(
            id = ID_BILL_SPLIT,
            title = "Chia tiền nhóm",
            subtitle = "Hóa đơn, hệ số & tài trợ",
            iconRes = R.drawable.ic_wallet,
            iconBgColorRes = R.color.tile_rose_bg,
            iconTintColorRes = R.color.tile_rose_fg,
            keywords = listOf(
                "chia tiền",
                "hóa đơn",
                "tính tiền",
                "góp tiền",
                "nhóm",
                "ăn uống",
                "nhậu",
                "cà phê",
                "trà sữa",
                "du lịch",
                "tài trợ",
                "hệ số",
                "cố định",
                "công nợ",
                "báo cáo",
                "PDF",
                "bill",
                "split"
            )
        )
    )
}
