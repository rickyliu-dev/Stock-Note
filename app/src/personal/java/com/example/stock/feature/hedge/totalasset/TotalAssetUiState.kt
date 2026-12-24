package com.example.stock.feature.hedge.totalasset

import com.example.stock.core.domain.asset.AssetChartMode
import com.example.stock.core.domain.asset.AssetHistoryPoint
import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.model.AssetHistoryRange
import com.example.stock.core.domain.totalasset.NetWorthGoalProgress
import com.example.stock.core.domain.totalasset.OtherAsset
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
 * @param percents 和 points 一一對應的 %：扣掉出入金時是累積報酬 %（時間加權），
 *   不扣時是相對區間第一天的漲跌 %（第一天合計 ≤ 0 時是空清單）
 * @param comparableAmounts 和 points 一一對應的金額，區間內刪掉的其他資產加回來（2026-12-24）；算不出 % 時圖畫這個
 * @param otherAssets 自己新增、還在用的其他資產（2026-12-24）
 * @param debtRecords 質押和貸款紀錄：手動紀錄沒填負債時，對話框用來推回那天
 * @param latest App 自動存的最新一筆（通常是今天），看組成用；不含手動紀錄
 * @param today 今天（新增手動紀錄的預設日期）
 * @param history 全部紀錄（自動＋手動，同一天用手動那筆），由新到舊，負債補好；右上時鐘的歷史清單用
 * @param recorded App 自動存的紀錄，負債是存下來的原值；重算負債用（2026-12-24）
 * @param historyFilter 歷史清單上次選的篩選（2026-12-22，預設全部）
 * @param followsAllAccounts 還沒選過帳戶：預設全部新台幣帳戶，之後新增的帳戶也自動算
 * @param chartValue 圖畫資產合計或淨值（2026-12-18）
 * @param flowAdjusted 區間漲跌有沒有扣掉出入金（2026-12-18，預設有）
 * @param adjustedChange 扣掉出入金後的區間變化；不扣時也算好，畫面只在 flowAdjusted 時顯示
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
    val comparableAmounts: List<Long> = emptyList(),
    val periodChange: TotalAssetPeriodChange? = null,
    val latest: TotalAssetSnapshot? = null,
    val today: LocalDate? = null,
    val history: List<TotalAssetSnapshot> = emptyList(),
    val recorded: List<TotalAssetSnapshot> = emptyList(),
    val historyFilter: TotalAssetHistoryFilter = TotalAssetHistoryFilter.ALL,
    val accounts: List<TotalAssetAccountRow> = emptyList(),
    val followsAllAccounts: Boolean = true,
    val chartValue: TotalAssetChartValue = TotalAssetChartValue.ASSET,
    val otherAssets: List<OtherAsset> = emptyList(),
    val debtRecords: List<DebtRecord> = emptyList(),
    val flowAdjusted: Boolean = true,
    val adjustedChange: TotalAssetFlowAdjustedChange? = null,
    val showMultiAccountTrend: Boolean = true,
    val multiTrendPoints: List<AssetHistoryPoint> = emptyList(),
    val multiTrendRange: AssetHistoryRange = AssetHistoryRange.MONTH,
    val multiTrendMode: AssetChartMode = AssetChartMode.TOTAL_ASSETS,
    val netWorthGoal: Long? = null,
    val goalProgress: NetWorthGoalProgress? = null
) {
    /** App 自動存過的日子（補手動紀錄時提示「這天 App 有記，會改用你填的」） */
    val recordedDates: Set<LocalDate> = recorded.map { it.date }.toSet()

    val hasDebtRecords: Boolean get() = debtRecords.isNotEmpty()

    /** 新增其他資產時預設從哪天開始算：App 第一筆自動紀錄那天，還沒有紀錄時用今天 */
    val firstRecordedDate: LocalDate? get() = recordedDates.minOrNull() ?: today
}
