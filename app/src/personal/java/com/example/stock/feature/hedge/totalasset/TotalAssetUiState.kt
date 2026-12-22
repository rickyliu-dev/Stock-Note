package com.example.stock.feature.hedge.totalasset

import com.example.stock.core.domain.asset.AssetChartMode
import com.example.stock.core.domain.asset.AssetHistoryPoint
import com.example.stock.core.domain.model.AssetHistoryRange
import com.example.stock.core.domain.totalasset.NetWorthGoalProgress
import com.example.stock.core.domain.totalasset.TotalAssetChartValue
import com.example.stock.core.domain.totalasset.TotalAssetFlowAdjustedChange
import com.example.stock.core.domain.totalasset.TotalAssetHistoryFilter
import com.example.stock.core.domain.totalasset.TotalAssetPeriodChange
import com.example.stock.core.domain.totalasset.TotalAssetRange
import com.example.stock.core.domain.totalasset.TotalAssetSnapshot
import kotlinx.datetime.LocalDate

/** 帳戶多選的一列 */
data class TotalAssetAccountRow(
    val accountId: Long,
    val name: String,
    val checked: Boolean,
    /** 有開現金管理才算得到現金；沒開時只算股票 */
    val hasCash: Boolean
)

/**
 * 整體資產頁（2026-12-18）。
 *
 * @param points 區間內的紀錄，由舊到新；debt 已經補好（舊的點用負債紀錄推回）
 * @param percents 和 points 一一對應的 %：扣掉入出金時是累積報酬 %（時間加權），
 *   不扣時是相對區間第一天的漲跌 %（第一天合計 ≤ 0 時是空清單）
 * @param latest App 自動存的最新一筆（通常是今天），看組成用；不含手動紀錄
 * @param today 今天（新增手動紀錄的預設日期）
 * @param history 全部紀錄（自動＋手動，同一天用手動那筆），由新到舊，負債補好；右上時鐘的歷史清單用
 * @param recordedDates App 自動存過的日子（補手動紀錄時提示「這天 App 有記，會改用你填的」）
 * @param historyFilter 歷史清單上次選的篩選（2026-12-22，預設全部）
 * @param followsAllAccounts 還沒選過帳戶：預設全部新台幣帳戶，之後新增的帳戶也自動算
 * @param chartValue 圖畫資產合計或淨值（2026-12-18）
 * @param hasDebtRecords 有沒有任何質押或貸款紀錄
 * @param flowAdjusted 區間漲跌有沒有扣掉入出金（2026-12-18，預設有）
 * @param adjustedChange 扣掉入出金後的區間變化；不扣時也算好，畫面只在 flowAdjusted 時顯示
 * @param showMultiAccountTrend 要不要顯示多帳戶走勢（2026-12-18，預設顯示）
 * @param multiTrendPoints 多帳戶走勢區間內的點（選的帳戶首頁資產走勢加總），由舊到新
 * @param netWorthGoal 淨值目標（元，2026-12-19）；沒設是 null
 * @param goalProgress 淨值目標的進度和照目前速度的推算；沒設目標或沒有紀錄時 null
 */
data class TotalAssetUiState(
    val isLoaded: Boolean = false,
    val range: TotalAssetRange = TotalAssetRange.MONTH,
    val points: List<TotalAssetSnapshot> = emptyList(),
    val percents: List<Double> = emptyList(),
    val periodChange: TotalAssetPeriodChange? = null,
    val latest: TotalAssetSnapshot? = null,
    val today: LocalDate? = null,
    val history: List<TotalAssetSnapshot> = emptyList(),
    val recordedDates: Set<LocalDate> = emptySet(),
    val historyFilter: TotalAssetHistoryFilter = TotalAssetHistoryFilter.ALL,
    val accounts: List<TotalAssetAccountRow> = emptyList(),
    val followsAllAccounts: Boolean = true,
    val chartValue: TotalAssetChartValue = TotalAssetChartValue.ASSET,
    val hasDebtRecords: Boolean = false,
    val flowAdjusted: Boolean = true,
    val adjustedChange: TotalAssetFlowAdjustedChange? = null,
    val showMultiAccountTrend: Boolean = true,
    val multiTrendPoints: List<AssetHistoryPoint> = emptyList(),
    val multiTrendRange: AssetHistoryRange = AssetHistoryRange.MONTH,
    val multiTrendMode: AssetChartMode = AssetChartMode.TOTAL_ASSETS,
    val netWorthGoal: Long? = null,
    val goalProgress: NetWorthGoalProgress? = null
)
