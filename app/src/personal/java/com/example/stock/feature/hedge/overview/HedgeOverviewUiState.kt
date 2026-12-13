package com.example.stock.feature.hedge.overview

import com.example.stock.core.domain.hedge.model.HedgeCashAccountRow
import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.model.SuffixedSymbolConflict
import kotlinx.datetime.Instant

/**
 * 週檢視頁的狀態。
 *
 * @param overview 週檢視的資料；null 代表還在讀取
 * @param isRefreshingQuotes 正在更新報價
 * @param lastQuotesRefreshedAt 這次開啟 App 之後最後一次更新報價的時間；null 代表還沒更新過
 * @param failedQuoteSymbols 上次更新時抓不到報價的代號（仍用舊報價或平均成本），期貨以「契約 月份」表示
 * @param futuresQuoteError 期交所資料整個抓不到時的原因（卡 3-6）；卡 30 起也包含保證金表的錯誤，多個原因用換行分開
 * @param symbolConflicts 還留著帶後綴代號、要選保留哪一筆的避險設定（雜項 19）
 * @param conflictToAsk 現在要跳對話框詢問的那一筆；按過「稍後再說」的這次不再問，null 代表不跳
 */
data class HedgeOverviewUiState(
    val overview: HedgeOverview? = null,
    val isRefreshingQuotes: Boolean = false,
    val lastQuotesRefreshedAt: Instant? = null,
    val failedQuoteSymbols: List<String> = emptyList(),
    val futuresQuoteError: String? = null,
    /** 雜項 27：只有期交所即時行情抓不到（日行情當備援）時的灰字提示 */
    val futuresIntradayNotice: String? = null,
    val symbolConflicts: List<SuffixedSymbolConflict> = emptyList(),
    val conflictToAsk: SuffixedSymbolConflict? = null,
    /** 卡 56：記錄出入金可以選的現金帳戶（勾選、開現金管理、新台幣） */
    val transferAccounts: List<HedgeCashAccountRow> = emptyList(),
    /** 說明書 v0.11：獎勵帳戶餘額（不算進總池） */
    val rewardBalance: Long = 0L
)
