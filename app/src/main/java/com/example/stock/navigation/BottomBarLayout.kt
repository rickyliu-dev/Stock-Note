package com.example.stock.navigation

/**
 * 首頁底部分頁列的排法（2026-12-16，原本右上角圖示太擠）。
 *
 * 固定三格：持股、統計、設定（Basic、personal 都有）；flavor 的功能入口（FeatureEntry）插在統計和設定中間。
 * 整列最多 [MAX_ITEMS] 格，放不下時最後一格改成「更多」，放不下的功能收進「更多」頁。
 * 例：personal 現在 = 持股、統計、波段、避險、設定（剛好 5 格，沒有「更多」）；Basic = 持股、統計、設定。
 * 再多一個功能時 = 持股、統計、波段、設定、更多（避險和新功能在「更多」頁）。
 */
object BottomBarLayout {
    const val MAX_ITEMS = 5

    /** 持股、統計、設定 */
    const val FIXED_ITEMS = 3

    data class Split<T>(val onBar: List<T>, val inMore: List<T>) {
        val hasMore: Boolean get() = inMore.isNotEmpty()
    }

    fun <T> split(features: List<T>, maxItems: Int = MAX_ITEMS, fixedItems: Int = FIXED_ITEMS): Split<T> {
        val slots = (maxItems - fixedItems).coerceAtLeast(0)
        if (features.size <= slots) return Split(features, emptyList())
        // 要留一格給「更多」
        val keep = (slots - 1).coerceAtLeast(0)
        return Split(features.take(keep), features.drop(keep))
    }
}
