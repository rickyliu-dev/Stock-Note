package com.example.stock.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController

/**
 * 首頁的功能入口插入點。
 * 核心不能 import flavor 的類別，所以由各 flavor 用 Hilt @IntoSet 提供實作；
 * 沒有提供時（例如 basic）會注入空集合，見 FeatureEntryModule。
 */
interface FeatureEntry {
    val title: String
    val icon: ImageVector
    val route: String

    /** 底部分頁列上的短標籤（2026-12-16）；沒覆寫就用 title */
    val shortTitle: String get() = title

    /**
     * 這個功能的起始畫面路由（2026-12-16）。route 是巢狀路由時要覆寫成它的 startDestination，
     * 底部分頁列靠它判斷「現在是不是停在這個分頁的第一頁」：是才顯示分頁列、並把這格標成選中。
     */
    val startRoute: String get() = route

    /**
     * 預設排序（2026-12-18）：數字小的排前面，一樣時照標題。使用者在「設定 → 底部導覽列」排過之後以他排的為準。
     */
    val defaultOrder: Int get() = 100

    fun NavGraphBuilder.register(navController: NavHostController)
}
