package com.example.stock.core.domain.asset

/**
 * 走勢圖選定期間的變化（雜項 12）。
 *
 * @param change 期間變化（總資產模式是總資產差；累積損益模式是累積損益差）
 * @param percent 百分比；總資產模式不顯示（被本金進出影響）為 null；
 *   累積損益模式是時間加權報酬率（含現金，見 [AssetChartCalculator.timeWeightedReturn]），沒有可算的區段時為 null
 * @param investedChange 總資產模式下「其中投入」；期初或期末沒有投入本金時為 null
 * @param profitChange 總資產模式下「其中損益」＝ change − investedChange；同上為 null
 */
data class AssetPeriodChange(
    val startDate: String,
    val endDate: String,
    val change: Double,
    val percent: Double?,
    val investedChange: Double?,
    val profitChange: Double?
)
