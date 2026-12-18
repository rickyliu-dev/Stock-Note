package com.example.stock.navigation

/**
 * 首頁底部分頁列的排法（2026-12-16，原本右上角圖示太擠；2026-12-18 改成順序可以在設定調）。
 *
 * 所有頁面（持股、統計、flavor 的功能、設定）排成一列順序：
 * - 全部 [MAX_ITEMS] 格以內：全部放在分頁列上（Basic = 持股、統計、設定）
 * - 超過：前 [MAX_ITEMS] − 1 個放在分頁列上，最後一格是「更多」，其他照順序放在「更多」頁
 * 例：personal 預設 = 持股、統計、波段、避險、更多（「更多」裡是資產、設定）。
 */
object BottomBarLayout {
    const val MAX_ITEMS = 5

    data class Split<T>(val onBar: List<T>, val inMore: List<T>) {
        val hasMore: Boolean get() = inMore.isNotEmpty()
    }

    /** [pages] 已經照使用者的順序排好 */
    fun <T> split(pages: List<T>, maxItems: Int = MAX_ITEMS): Split<T> {
        if (pages.size <= maxItems) return Split(pages, emptyList())
        // 要留一格給「更多」
        val keep = (maxItems - 1).coerceAtLeast(0)
        return Split(pages.take(keep), pages.drop(keep))
    }

    /**
     * 套用存起來的順序：存過的照存的順序排在前面（已經不存在的頁面、重複的略過），
     * 沒存過的（例如之後新加的功能）照預設順序接在後面。
     */
    fun <T> applyOrder(defaultPages: List<T>, savedKeys: List<String>, key: (T) -> String): List<T> {
        val byKey = defaultPages.associateBy(key)
        val ordered = savedKeys.distinct().mapNotNull { byKey[it] }
        val placed = ordered.map(key).toSet()
        return ordered + defaultPages.filter { key(it) !in placed }
    }

    /** 把第 [from] 個移到第 [to] 個（設定頁的上移、下移）；超出範圍時原樣回傳 */
    fun <T> move(pages: List<T>, from: Int, to: Int): List<T> {
        if (from !in pages.indices || to !in pages.indices || from == to) return pages
        val result = pages.toMutableList()
        val item = result.removeAt(from)
        result.add(to, item)
        return result
    }
}
