package com.example.stock.feature.hedge

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.example.stock.feature.hedge.cash.HedgeCashAccountsScreen
import com.example.stock.feature.hedge.common.HedgeRoutes
import com.example.stock.feature.hedge.common.HedgeThemed
import com.example.stock.feature.hedge.debt.DebtsScreen
import com.example.stock.feature.hedge.futures.FuturesPositionsScreen
import com.example.stock.feature.hedge.history.HedgeHistoryScreen
import com.example.stock.feature.hedge.overview.HedgeOverviewScreen
import com.example.stock.feature.hedge.settings.FuturesContractSpecsScreen
import com.example.stock.feature.hedge.settings.HedgeRulesScreen
import com.example.stock.feature.hedge.settings.HedgeSettingsScreen
import com.example.stock.feature.hedge.simulation.HedgeSimulationScreen
import com.example.stock.feature.hedge.symbols.HedgeSymbolsScreen
import com.example.stock.feature.hedge.totalasset.TotalAssetScreen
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

    override fun NavGraphBuilder.register(navController: NavHostController) {
        val onBack: () -> Unit = { navController.popBackStack() }
        val onNavigate: (String) -> Unit = { destination -> navController.navigate(destination) }

        // 避險頁改版：整組避險畫面套同一個主題顏色（設定頁可換）。主題的 ViewModel 掛在 GRAPH 上，
        // 每個畫面拿到同一份，設定頁一換，返回後其他頁也跟著換
        fun NavGraphBuilder.hedgeScreen(destination: String, content: @Composable (graphOwner: ViewModelStoreOwner) -> Unit) {
            composable(route = destination) { entry ->
                val graphEntry = remember(entry) { navController.getBackStackEntry(HedgeRoutes.GRAPH) }
                HedgeThemed(owner = graphEntry) { content(graphEntry) }
            }
        }

        // 這裡不能寫 route：在 NavGraphBuilder 的 extension 中會解析成 NavGraphBuilder.route（String?），
        // 所以路由一律用 HedgeRoutes 的常數
        navigation(startDestination = HedgeRoutes.OVERVIEW, route = HedgeRoutes.GRAPH) {
            hedgeScreen(HedgeRoutes.OVERVIEW) { HedgeOverviewScreen(onNavigate = onNavigate) }
            hedgeScreen(HedgeRoutes.SETTINGS) { graphOwner ->
                HedgeSettingsScreen(onBack = onBack, onNavigate = onNavigate, themeOwner = graphOwner)
            }
            hedgeScreen(HedgeRoutes.SYMBOLS) { HedgeSymbolsScreen(onBack = onBack) }
            hedgeScreen(HedgeRoutes.FUTURES) { FuturesPositionsScreen(onBack = onBack) }
            hedgeScreen(HedgeRoutes.HISTORY) { HedgeHistoryScreen(onBack = onBack) }
            hedgeScreen(HedgeRoutes.RULES) { HedgeRulesScreen(onBack = onBack) }
            hedgeScreen(HedgeRoutes.CONTRACTS) { FuturesContractSpecsScreen(onBack = onBack) }
            hedgeScreen(HedgeRoutes.SIMULATION) { HedgeSimulationScreen(onBack = onBack) }
            hedgeScreen(HedgeRoutes.CASH_ACCOUNTS) { HedgeCashAccountsScreen(onBack = onBack) }
            hedgeScreen(HedgeRoutes.TRANSFERS) { FuturesCashTransfersScreen(onBack = onBack) }
            hedgeScreen(HedgeRoutes.TOTAL_ASSET) { TotalAssetScreen(onBack = onBack, onNavigate = onNavigate) }
            hedgeScreen(HedgeRoutes.DEBTS) { DebtsScreen(onBack = onBack) }
        }
    }
}
