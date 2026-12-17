package com.example.stock.feature.report

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.example.stock.navigation.AllScreens

fun NavGraphBuilder.reportGraph() {
    composable(route = AllScreens.Report.route) {
        ReportScreen()
    }
}
