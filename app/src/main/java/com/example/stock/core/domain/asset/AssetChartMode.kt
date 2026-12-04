package com.example.stock.core.domain.asset

/** 資產走勢圖顯示的數值（雜項 12） */
enum class AssetChartMode(val label: String) {
    /** 總資產（含投入的錢），預設 */
    TOTAL_ASSETS("總資產"),

    /** 累積損益＝總資產 − 投入本金；入金、匯入不會讓線跳上去 */
    CUMULATIVE_PROFIT("累積損益")
}
