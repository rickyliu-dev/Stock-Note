package com.example.stock.feature.hedge

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.example.stock.feature.hedge.alert.MaintenanceAlertScreen
import com.example.stock.feature.hedge.cash.HedgeCashAccountsScreen
import com.example.stock.feature.hedge.common.HedgeRoutes
import com.example.stock.feature.hedge.decision.HedgeDecisionLogScreen
import com.example.stock.feature.hedge.futures.FuturesPositionsScreen
import com.example.stock.feature.hedge.history.HedgeHistoryScreen
import com.example.stock.feature.hedge.overview.HedgeOverviewScreen
import com.example.stock.feature.hedge.settings.FuturesContractSpecsScreen
import com.example.stock.feature.hedge.settings.HedgeRulesScreen
import com.example.stock.feature.hedge.settings.HedgeSettingsScreen
import com.example.stock.feature.hedge.simulation.HedgeSimulationScreen
import com.example.stock.feature.hedge.symbols.HedgeSymbolsScreen
import com.example.stock.feature.hedge.transfers.FuturesCashTransfersScreen
import com.example.stock.navigation.FeatureEntry
import javax.inject.Inject

/**
 * 避險功能的首頁入口（只有 personal 有），由 HedgeModule 用 @IntoSet 放進 Set<FeatureEntry>。
 *
 * 避險有好幾個畫面，所以註冊成一組巢狀路由（navigation graph）：
 * 首頁導到 HedgeRoutes.GRAPH，進去的起始畫面是避險頁（期貨／選擇權分頁），其他頁從避險頁或設定頁進入。
 */
class HedgeFeatureEntry @Inject constructor() : FeatureEntry {
    override val title = "避險"
    override val icon: ImageVector = Icons.Default.Shield
    override val route = HedgeRoutes.GRAPH
    override val startRoute = HedgeRoutes.OVERVIEW

    // 預設導覽列順序：波段、避險、資產（設定可改）
    override val defaultOrder = 20

    override fun NavGraphBuilder.register(navController: NavHostController) {
        val onBack: () -> Unit = { navController.popBackStack() }
        val onNavigate: (String) -> Unit = { destination -> navController.navigate(destination) }

        // 這裡不能寫 route：在 NavGraphBuilder 的 extension 中會解析成 NavGraphBuilder.route（String?），
        // 所以路由一律用 HedgeRoutes 的常數
        navigation(startDestination = HedgeRoutes.OVERVIEW, route = HedgeRoutes.GRAPH) {
            composable(route = HedgeRoutes.OVERVIEW) { HedgeOverviewScreen(onNavigate = onNavigate) }
            composable(route = HedgeRoutes.SETTINGS) { HedgeSettingsScreen(onBack = onBack, onNavigate = onNavigate) }
            composable(route = HedgeRoutes.SYMBOLS) { HedgeSymbolsScreen(onBack = onBack) }
            composable(route = HedgeRoutes.FUTURES) { FuturesPositionsScreen(onBack = onBack) }
            composable(route = HedgeRoutes.HISTORY) { HedgeHistoryScreen(onBack = onBack) }
            composable(route = HedgeRoutes.RULES) { HedgeRulesScreen(onBack = onBack) }
            composable(route = HedgeRoutes.CONTRACTS) { FuturesContractSpecsScreen(onBack = onBack) }
            composable(route = HedgeRoutes.SIMULATION) { HedgeSimulationScreen(onBack = onBack) }
            composable(route = HedgeRoutes.CASH_ACCOUNTS) { HedgeCashAccountsScreen(onBack = onBack) }
            composable(route = HedgeRoutes.TRANSFERS) { FuturesCashTransfersScreen(onBack = onBack) }
            composable(route = HedgeRoutes.ALERTS) { MaintenanceAlertScreen(onBack = onBack) }
            composable(route = HedgeRoutes.DECISIONS) { HedgeDecisionLogScreen(onBack = onBack) }
        }
    }
}
