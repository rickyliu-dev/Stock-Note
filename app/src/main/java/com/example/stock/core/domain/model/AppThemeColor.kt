package com.example.stock.core.domain.model

/**
 * 整個 App 的主題顏色（2026-12-18 從避險設定搬到主設定，Basic 和 personal 都有）。
 * 只換主色與底色；狀態色（賺賠紅綠、維持率綠、比例橘、缺口紅）不跟主題換。
 *
 * @param label 設定頁顯示的名稱
 */
enum class AppThemeColor(val label: String) {
    /** 墨綠（避險頁改版設計稿的預設） */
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
        fun fromKey(key: String?): AppThemeColor = entries.firstOrNull { it.name == key } ?: DEFAULT
    }
}
