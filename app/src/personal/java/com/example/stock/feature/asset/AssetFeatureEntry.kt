package com.example.stock.feature.asset

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.example.stock.feature.hedge.common.HedgeThemed
import com.example.stock.navigation.FeatureEntry
import javax.inject.Inject

/**
 * 資產頁的首頁入口（2026-12-18，只有 personal 有，Basic 看不到），由 HedgeModule 用 @IntoSet 放進 Set<FeatureEntry>。
 * 整體資產（含避險）和負債（質押、貸款）合在這一頁，從避險頁搬出來；畫面元件沿用避險的，主題顏色也跟避險設定一樣。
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
            composable(route = AssetRoutes.OVERVIEW) { entry ->
                val graphEntry = remember(entry) { navController.getBackStackEntry(AssetRoutes.GRAPH) }
                HedgeThemed(owner = graphEntry) { AssetScreen() }
            }
        }
    }
}
