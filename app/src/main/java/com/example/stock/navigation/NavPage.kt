package com.example.stock.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.flow.Flow

/**
 * 可以放在底部分頁列（或「更多」）的一個頁面（2026-12-18）。
 *
 * @param key 存順序用的代號：持股 home、統計 report、設定 settings，flavor 功能用它的 route
 * @param label 分頁列上的短標籤
 * @param title 「更多」頁和設定頁顯示的完整名稱
 * @param route 點了要導去的路由（功能是巢狀路由時就是它的 GRAPH）
 * @param startRoute 這頁第一個畫面的路由；停在這裡時顯示分頁列
 */
data class NavPage(
    val key: String,
    val label: String,
    val title: String,
    val icon: ImageVector,
    val route: String,
    val startRoute: String
) {
    val isHome: Boolean get() = key == HOME_KEY

    companion object {
        const val HOME_KEY = "home"
        const val REPORT_KEY = "report"
        const val SETTINGS_KEY = "settings"

        /** 預設順序：持股、統計、flavor 功能（照 defaultOrder，再照標題）、設定。Basic 沒有 flavor 功能 */
        fun defaults(featureEntries: Collection<FeatureEntry>): List<NavPage> = buildList {
            add(NavPage(HOME_KEY, "持股", "持股", Icons.Default.Home, AllScreens.Home.route, AllScreens.Home.route))
            add(NavPage(REPORT_KEY, "統計", "統計", Icons.Default.BarChart, AllScreens.Report.route, AllScreens.Report.route))
            featureEntries
                .sortedWith(compareBy<FeatureEntry>({ it.defaultOrder }, { it.title }))
                .forEach { add(NavPage(it.route, it.shortTitle, it.title, it.icon, it.route, it.startRoute)) }
            add(
                NavPage(
                    SETTINGS_KEY,
                    "設定",
                    "設定",
                    Icons.Default.Settings,
                    AllScreens.Settings.route,
                    AllScreens.Settings.route
                )
            )
        }
    }
}

/** 底部導覽列順序（2026-12-18）：存頁面代號的順序 */
interface NavOrderRepository {
    /** 沒排過時是空的 */
    val savedKeys: Flow<List<String>>

    suspend fun save(keys: List<String>)

    suspend fun reset()
}
