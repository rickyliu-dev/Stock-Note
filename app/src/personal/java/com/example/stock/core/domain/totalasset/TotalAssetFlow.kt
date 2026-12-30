package com.example.stock.core.domain.totalasset

import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/**
 * 一筆從外面放進「整體資產」或拿出去的錢（2026-12-18，「扣掉出入金」用）。
 * 正數 = 放進來（例如薪水轉進帳戶），負數 = 拿出去。帳戶之間互轉兩邊都會記，加起來是 0。
 *
 * @param accountId 核心帳戶 id；期貨出入金和其他資產是 null
 */
data class TotalAssetFlow(
    val date: LocalDate,
    val amount: Long,
    val kind: TotalAssetFlowKind,
    val accountId: Long? = null
)

enum class TotalAssetFlowKind {
    /** 有開現金管理的帳戶：入金（+）、出金（−） */
    CASH,

    /** 有開現金管理的帳戶：「調整」把餘額改掉的差額，當成外面放進來或拿出去的錢 */
    ADJUSTMENT,

    /** 沒開現金管理的帳戶：買股的錢從外面來（+），賣出、股息、減資退款拿出去（−） */
    NO_CASH_TRADE,

    /** 換帳戶的股票（2026-12-30）：移進來那天照市值 +、移出去 −；兩個帳戶都有選時抵掉 */
    STOCK_MOVE,

    /** 期貨出入金：期貨入金（+）、期貨出金（−）；另一邊的現金帳戶那筆也會記，帳戶有選時兩邊抵掉 */
    FUTURES,

    /** 其他資產（2026-12-24）：開始算、從 0 改成有金額（+），改成 0（−）；勾了「這是現金」的每次增減都算；見 [OtherAssetCalculator.flows] */
    OTHER_ASSET
}

/** 向核心取各帳戶的出入金（2026-12-18）；實作在 core/data/hedge，包住核心的交易紀錄 */
interface TotalAssetFlowSource {

    /** 所有帳戶（不分幣別、不分有沒有選）的出入金，由舊到新 */
    fun observeAccountFlows(): Flow<List<TotalAssetFlow>>
}

/** 資產頁的顯示設定（2026-12-18），存在 user_settings DataStore */
interface TotalAssetDisplayPreferences {

    /** 區間漲跌要不要扣掉出入金；預設要 */
    val flowAdjustedFlow: Flow<Boolean>

    suspend fun setFlowAdjusted(enabled: Boolean)

    /** 要不要顯示「多帳戶走勢」；預設顯示 */
    val showMultiAccountTrendFlow: Flow<Boolean>

    suspend fun setShowMultiAccountTrend(show: Boolean)

    /** 淨值目標（元，2026-12-19）；沒設是 null */
    val netWorthGoalFlow: Flow<Long?>

    /** null 代表清掉目標 */
    suspend fun setNetWorthGoal(goal: Long?)

    /** 歷史清單（區間漲跌右上時鐘）上次選的篩選（2026-12-22）；預設全部 */
    val historyFilterFlow: Flow<TotalAssetHistoryFilter>

    suspend fun setHistoryFilter(filter: TotalAssetHistoryFilter)
}
