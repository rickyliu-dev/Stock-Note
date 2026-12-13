package com.example.stock.feature.hedge.futures

import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesManualPrice
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.model.FuturesQuote
import kotlinx.datetime.LocalDate

/**
 * 期貨部位頁的狀態。
 *
 * @param manualPrices 已輸入的手動現價（顯示「x 天前輸入」用）
 * @param quotes 期交所自動抓到的價格；平倉已過結算日的部位時，預帶該月份最後一次的價格（雜項 21）
 * @param today 新增／平倉時日期欄位的預設值
 * @param grouped true = 彙總（同契約月份多空合成一列），false = 明細（雜項 28）
 */
data class FuturesPositionsUiState(
    val isLoading: Boolean = true,
    val open: List<FuturesPositionValuation> = emptyList(),
    val closed: List<FuturesPositionValuation> = emptyList(),
    val specs: List<FuturesContractSpec> = emptyList(),
    val manualPrices: List<FuturesManualPrice> = emptyList(),
    val quotes: List<FuturesQuote> = emptyList(),
    val today: LocalDate,
    val grouped: Boolean = false
)
