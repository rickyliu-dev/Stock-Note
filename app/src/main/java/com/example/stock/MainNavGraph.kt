package com.example.stock

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.stock.feature.addTransaction.addTransactionGraph
import com.example.stock.feature.detail.detailGraph
import com.example.stock.feature.home.homeGraph
import com.example.stock.feature.more.MoreScreen
import com.example.stock.feature.report.reportGraph
import com.example.stock.feature.setting.settingsGraph
import com.example.stock.navigation.AllScreens
import com.example.stock.navigation.BottomBarLayout
import com.example.stock.navigation.MainViewModel

/**
 * 底部分頁列的一格（2026-12-16）。
 * @param route 點了要導去的路由（功能入口是巢狀路由時就是它的 GRAPH）
 * @param rootRoute 這個分頁第一頁的路由；已經停在這頁時再點不會重複導覽
 * @param selectedRoutes 停在這些畫面時顯示分頁列、並把這格標成選中
 */
private data class BottomTab(
    val label: String,
    val icon: ImageVector,
    val route: String,
    val rootRoute: String,
    val selectedRoutes: Set<String> = setOf(rootRoute)
)

private val TabSelectedColor = Color(0xFFEF4444)
private const val TAB_FADE_MILLIS = 200

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainNavGraph(
    navController: NavHostController = rememberNavController(),
    mainViewModel: MainViewModel = hiltViewModel()
) {
    // 底部分頁列：持股、統計、flavor 功能（basic 沒有）、設定；放不下時最後一格是「更多」，見 BottomBarLayout
    val split = remember(mainViewModel) { BottomBarLayout.split(mainViewModel.featureEntries) }
    val tabs = remember(split) {
        buildList {
            add(BottomTab("持股", Icons.Default.Home, AllScreens.Home.route, AllScreens.Home.route))
            add(BottomTab("統計", Icons.Default.BarChart, AllScreens.Report.route, AllScreens.Report.route))
            split.onBar.forEach { entry ->
                add(BottomTab(entry.shortTitle, entry.icon, entry.route, entry.startRoute))
            }
            add(BottomTab("設定", Icons.Default.Settings, AllScreens.Settings.route, AllScreens.Settings.route))
            if (split.hasMore) {
                add(
                    BottomTab(
                        label = "更多",
                        icon = Icons.Default.MoreHoriz,
                        route = AllScreens.More.route,
                        rootRoute = AllScreens.More.route,
                        // 從「更多」頁進去的功能，第一頁也顯示分頁列，選中的是「更多」
                        selectedRoutes = setOf(AllScreens.More.route) + split.inMore.map { it.startRoute }
                    )
                )
            }
        }
    }
    // 只有停在各分頁的第一頁才顯示分頁列；詳情、新增交易、各功能的子畫面都是全螢幕
    val barRoutes = remember(tabs) { tabs.flatMap { it.selectedRoutes }.toSet() }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val selectedTab = tabs.firstOrNull { tab -> currentRoute != null && currentRoute in tab.selectedRoutes }

    Scaffold(
        // 系統列的 inset 交給各畫面自己的 Scaffold 和 NavigationBar 處理，這層只負責分頁列的高度
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (selectedTab != null) {
                NavigationBar(containerColor = Color.White) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = tab == selectedTab,
                            onClick = {
                                if (currentRoute != tab.rootRoute) navController.navigateToTab(tab.route)
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = TabSelectedColor,
                                selectedTextColor = TabSelectedColor,
                                indicatorColor = TabSelectedColor.copy(alpha = 0.12f)
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AllScreens.Home.route,
            // 分頁列有顯示時，內容停在分頁列上方（首頁右下角的 + 也會跟著往上，不會被擋住）
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
            // 分頁之間切換用淡入淡出；進出子畫面維持原本的左右滑動
            enterTransition = {
                if (isTabSwitch(barRoutes)) fadeIn(tween(TAB_FADE_MILLIS)) else AppNavAnimations.enterTransition(this)
            },
            exitTransition = {
                if (isTabSwitch(barRoutes)) fadeOut(tween(TAB_FADE_MILLIS)) else AppNavAnimations.exitTransition(this)
            },
            popEnterTransition = {
                if (isTabSwitch(barRoutes)) fadeIn(tween(TAB_FADE_MILLIS)) else AppNavAnimations.popEnterTransition(this)
            },
            popExitTransition = {
                if (isTabSwitch(barRoutes)) fadeOut(tween(TAB_FADE_MILLIS)) else AppNavAnimations.popExitTransition(this)
            }
        ) {
            // 首頁
            homeGraph(
                mainViewModel = mainViewModel,
                onNavigateToDetail = { symbol ->
                    navController.navigate(AllScreens.Detail.createRoute(symbol))
                },
                onNavigateToAdd = {
                    navController.navigate(AllScreens.AddTransaction.createRoute(null))
                },
                onNavigateToFeature = { route ->
                    navController.navigate(route)
                }
            )

            // flavor 提供的功能（basic 為空集合）
            mainViewModel.featureEntries.forEach { entry ->
                with(entry) { register(navController) }
            }

            // 底部分頁列放不下的功能（現在用不到，功能超過 5 格時才會出現）
            composable(route = AllScreens.More.route) {
                MoreScreen(
                    entries = split.inMore,
                    onOpen = { route -> navController.navigate(route) }
                )
            }

            // 統計報表
            reportGraph(
                onBackClick = { navController.popBackStack() }
            )

            // 詳情頁
            detailGraph(
                onBackClick = {
                    navController.popBackStack()
                },
                onNavigateToAdd = { symbol, name ->
                    navController.navigate(AllScreens.AddTransaction.createRoute(symbol, name = name))
                },
                onNavigateToEdit = { symbol, name, id ->
                    navController.navigate(AllScreens.AddTransaction.createRoute(symbol = symbol, name = name, id = id))
                }
            )

            // 新增交易
            addTransactionGraph(
                onBackClick = { navController.popBackStack() }
            )

            settingsGraph(
                navController = navController,
                onBackClick = { navController.popBackStack() }
            )

            // flavor 提供的設定分類（basic 為空集合）
            mainViewModel.settingsEntries.forEach { entry ->
                with(entry) { register(navController) }
            }
        }
    }
}

/**
 * 點底部分頁：回到持股就直接退回首頁；其他分頁一律疊在首頁上面（先清掉首頁上面的頁），
 * 所以在任何分頁按返回鍵都是回到持股。
 */
private fun NavHostController.navigateToTab(route: String) {
    if (route == AllScreens.Home.route) {
        popBackStack(AllScreens.Home.route, inclusive = false)
    } else {
        navigate(route) {
            popUpTo(AllScreens.Home.route)
            launchSingleTop = true
        }
    }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(barRoutes: Set<String>): Boolean {
    val from = initialState.destination.route ?: return false
    val to = targetState.destination.route ?: return false
    return from in barRoutes && to in barRoutes
}
