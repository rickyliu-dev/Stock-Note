package com.example.stock.feature.setting

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.example.stock.feature.setting.dataimport.ImportPreviewScreen
import com.example.stock.feature.setting.display.DisplaySettingsScreen
import com.example.stock.feature.setting.navorder.NavOrderScreen
import com.example.stock.feature.setting.dividend.DividendReminderSettingsScreen
import com.example.stock.feature.setting.twStock.DashboardSortingScreen
import com.example.stock.feature.setting.twStock.TaiwanStockSettingsScreen
import com.example.stock.navigation.AllScreens

fun NavGraphBuilder.settingsGraph(
    navController: NavHostController
) {
    navigation(
        startDestination = AllScreens.Settings.route,
        route = "settings_root"
    ) {
        // 設定主頁面
        composable(route = AllScreens.Settings.route) {
            SettingsMainScreen(
                onNavigate = { route ->
                    navController.navigate(route)
                }
            )
        }

        // 雲端備份
        composable(route = AllScreens.CloudBackup.route) {
            CloudBackupScreen(
                onBack = { navController.popBackStack() }
            )
        }

        // 顯示設定（雜項 14）
        composable(route = AllScreens.DisplaySettings.route) {
            DisplaySettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }

        // 配息提醒（2026-12-15）
        composable(route = AllScreens.DividendReminderSettings.route) {
            DividendReminderSettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }

        // 底部導覽列順序（2026-12-18）
        composable(route = AllScreens.NavOrderSettings.route) {
            NavOrderScreen(
                onBack = { navController.popBackStack() }
            )
        }

        // 帳戶管理
        composable(route = AllScreens.AccountManagement.route) {
            AccountManagementScreen(
                onBack = { navController.popBackStack() }
            )
        }

        // 台股設定
        composable(route = AllScreens.SettingsTw.Fees.route) {
            TaiwanStockSettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(route = AllScreens.SettingsTw.Sorting.route) {
            DashboardSortingScreen(
                onBack = { navController.popBackStack() }
            )
        }

        // 從其他 App 轉入（卡 2a）：匯入成功後回到首頁（ViewModel 已切到目標帳戶）
        composable(route = AllScreens.ImportPreview.route) {
            ImportPreviewScreen(
                onBack = { navController.popBackStack() },
                onImported = { navController.popBackStack(AllScreens.Home.route, inclusive = false) }
            )
        }

        // 美股、虛擬貨幣設定只在 personal，由 SettingsEntry 註冊路由（見 MainNavGraph）
    }
}