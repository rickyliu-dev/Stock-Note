package com.example.stock.core.domain.hedge.model

/**
 * 避險頁的主題顏色（避險頁改版設計稿，2026-12-14）。只換避險這組畫面的主色與底色；
 * 狀態色（維持率綠、比例橘、缺口紅）不跟主題換。
 *
 * @param label 設定頁顯示的名稱
 */
enum class HedgeThemeColor(val label: String) {
    /** 墨綠（設計稿預設） */
    GREEN("墨綠"),

    /** 石墨灰 */
    GRAPHITE("石墨灰"),

    /** 深藍 */
    NAVY("深藍"),

    /** 原本的紫：不覆蓋 App 本來的配色 */
    PURPLE("紫（原本）");

    companion object {
        val DEFAULT = GREEN

        /** 存檔的字串 → 主題；沒存過或認不得時用預設 */
        fun fromKey(key: String?): HedgeThemeColor = entries.firstOrNull { it.name == key } ?: DEFAULT
    }
}
