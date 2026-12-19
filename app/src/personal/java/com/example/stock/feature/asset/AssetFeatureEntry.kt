package com.example.stock.feature.asset

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.example.stock.core.domain.totalasset.report.MonthlyReportLinks
import com.example.stock.feature.asset.report.MonthlyReportScreen
import com.example.stock.navigation.FeatureEntry
import javax.inject.Inject

/**
 * 資產頁的首頁入口（2026-12-18，只有 personal 有，Basic 看不到），由 HedgeModule 用 @IntoSet 放進 Set<FeatureEntry>。
 * 整體資產（含避險）和負債（質押、貸款）合在這一頁，從避險頁搬出來；畫面元件沿用避險的；主題顏色跟整個 App 一樣（主設定裡改）。
 */
class AssetFeatureEntry @Inject constructor() : FeatureEntry {
    override val title = "資產"
    override val icon: ImageVector = Icons.Default.AccountBalanceWallet
    override val route = AssetRoutes.GRAPH
    override val startRoute = AssetRoutes.OVERVIEW

    // 預設排在波段、避險後面（導覽列順序可以在設定改）
    override val defaultOrder = 30

    override fun NavGraphBuilder.register(navController: NavHostController) {
        // 路由一律用 AssetRoutes 的常數（同 HedgeFeatureEntry 的說明）
        navigation(startDestination = AssetRoutes.OVERVIEW, route = AssetRoutes.GRAPH) {
            composable(route = AssetRoutes.OVERVIEW) {
                AssetScreen(onOpenMonthlyReport = { navController.navigate(AssetRoutes.monthlyReport()) })
            }
            // 2026-12-19：每月資產月報；通知點進來用深層連結帶那個月
            composable(
                route = AssetRoutes.MONTHLY_REPORT,
                arguments = listOf(
                    navArgument(AssetRoutes.ARG_MONTH) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                ),
                deepLinks = listOf(
                    navDeepLink { uriPattern = MonthlyReportLinks.URI_PATTERN }
                )
            ) {
                MonthlyReportScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
