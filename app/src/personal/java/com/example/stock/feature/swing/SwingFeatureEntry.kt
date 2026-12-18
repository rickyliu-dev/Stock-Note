package com.example.stock.feature.swing

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import com.example.stock.feature.swing.common.SwingRoutes
import com.example.stock.feature.swing.overview.SwingOverviewScreen
import com.example.stock.feature.swing.settings.SwingSettingsScreen
import com.example.stock.feature.swing.settlement.SwingSettlementScreen
import com.example.stock.navigation.FeatureEntry
import javax.inject.Inject

/**
 * 波段帳戶季結算的首頁入口（卡 41，只有 personal 有），由 SwingModule 用 @IntoSet 放進 Set<FeatureEntry>。
 * 註冊成一組巢狀路由：起始畫面是總覽頁，結算頁、設定頁從總覽頁（或到期詢問對話框）進入。
 */
class SwingFeatureEntry @Inject constructor() : FeatureEntry {
    override val title = "波段季結算"
    override val icon: ImageVector = Icons.Default.Timeline
    override val route = SwingRoutes.GRAPH
    override val shortTitle = "波段"
    override val startRoute = SwingRoutes.OVERVIEW

    // 預設導覽列順序：波段、避險、資產（設定可改）
    override val defaultOrder = 10

    override fun NavGraphBuilder.register(navController: NavHostController) {
        val onBack: () -> Unit = { navController.popBackStack() }
        val onNavigate: (String) -> Unit = { navController.navigate(it) }
        val settlementArguments = listOf(
            navArgument(SwingRoutes.ARG_MODE) { type = NavType.StringType },
            navArgument(SwingRoutes.ARG_YEAR) { type = NavType.IntType },
            navArgument(SwingRoutes.ARG_QUARTER) { type = NavType.IntType }
        )

        // 路由一律用 SwingRoutes 的常數（同 HedgeFeatureEntry 的說明）
        navigation(startDestination = SwingRoutes.OVERVIEW, route = SwingRoutes.GRAPH) {
            composable(route = SwingRoutes.OVERVIEW) { SwingOverviewScreen(onNavigate = onNavigate) }
            composable(route = SwingRoutes.SETTINGS) { SwingSettingsScreen(onBack = onBack) }
            composable(route = SwingRoutes.SETTLEMENT, arguments = settlementArguments) {
                SwingSettlementScreen(onBack = onBack)
            }
        }
    }
}
