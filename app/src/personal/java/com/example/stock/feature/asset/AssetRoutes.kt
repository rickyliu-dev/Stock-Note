package com.example.stock.feature.asset

import com.example.stock.core.domain.totalasset.report.MonthlyReportLinks

/** 資產頁的路由（2026-12-18，只有 Pro）。GRAPH 是底部分頁列／「更多」導去的入口 */
object AssetRoutes {
    const val GRAPH = "asset"
    const val OVERVIEW = "asset/overview"

    /** 每月資產月報（2026-12-19）；month 選填（「2026-11」），通知點進來時帶那個月 */
    const val ARG_MONTH = MonthlyReportLinks.ARG_MONTH
    const val MONTHLY_REPORT = "asset/monthly-report?$ARG_MONTH={$ARG_MONTH}"

    fun monthlyReport(month: String? = null): String =
        if (month == null) "asset/monthly-report" else "asset/monthly-report?$ARG_MONTH=$month"
}
