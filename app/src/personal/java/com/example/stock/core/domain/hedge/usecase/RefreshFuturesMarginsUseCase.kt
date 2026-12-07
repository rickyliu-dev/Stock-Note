package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.TaifexIndexFuturesNames
import com.example.stock.core.domain.hedge.calc.TaifexMarginParser
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesMarginChange
import com.example.stock.core.domain.hedge.model.FuturesMarginRefreshResult
import com.example.stock.core.domain.hedge.model.TaifexMargin
import com.example.stock.core.domain.hedge.model.TaifexMarginTable
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import com.example.stock.core.domain.hedge.repository.FuturesMarginFetcher
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * 從期交所保證金一覽表更新契約設定的每口原始保證金（卡 30）。
 *
 * - 和期貨價格一起由 RefreshFuturesDataUseCase 執行（週檢視頁按鈕、打開週檢視頁、首頁「更新」，雜項 24）；不背景排程。
 * - 對象：有期交所代碼、而且開著自動更新的契約，不限有沒有部位（加空試算沒有部位時也會用預設契約）。
 * - 指數期貨查股價指數類的表（用中文名稱對照，[TaifexIndexFuturesNames]）；其他代碼查 ETF 股票期貨的表。
 *   一般個股期貨的表只公布比例、沒有金額（2026-11-22 實測），所以個股期貨會列為抓不到，維持手動。
 * - 數字不同才更新並記公告日期；相同不寫、不提示。抓不到的契約舊值不動。一張表失敗不影響其他表的契約。
 * - 只動契約設定；T 與維持率紀錄的原始保證金合計不動（使用者每週照券商對帳單輸入）。
 */
class RefreshFuturesMarginsUseCase @Inject constructor(
    private val specRepository: FuturesContractSpecRepository,
    private val fetcher: FuturesMarginFetcher
) {

    /** @param skip 期貨價格 1 小時內已更新過時傳 true，保證金看同一個時間，不送請求 */
    suspend operator fun invoke(skip: Boolean = false): FuturesMarginRefreshResult {
        if (skip) return FuturesMarginRefreshResult(skipped = true)
        val targets = specRepository.observeAll().first()
            .filter { it.marginAutoUpdate && !it.quoteCode.isNullOrBlank() }
        if (targets.isEmpty()) return FuturesMarginRefreshResult(skipped = true)

        val needIndex = targets.any { TaifexIndexFuturesNames.isIndexFutures(it.quoteCode!!) }
        val needStock = targets.any { !TaifexIndexFuturesNames.isIndexFutures(it.quoteCode!!) }
        val tables = buildList {
            if (needStock) add(TaifexMarginTable.STOCK_FUTURES_ETF)
            if (needIndex) add(TaifexMarginTable.INDEX_FUTURES)
        }

        val marginsByTable = mutableMapOf<TaifexMarginTable, Map<String, TaifexMargin>>()
        val errors = mutableListOf<String>()
        for (table in tables) {
            try {
                marginsByTable[table] = TaifexMarginParser.parse(fetcher.fetch(table)).associateBy { it.contract }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errors += "${table.label}：${e.message ?: e.javaClass.simpleName}"
            }
        }

        val changes = mutableListOf<FuturesMarginChange>()
        val failed = mutableListOf<String>()
        for (spec in targets) {
            val margin = find(spec, marginsByTable)
            if (margin == null) {
                failed += spec.code
                continue
            }
            if (margin.initialMargin != spec.originalMarginPerLot) {
                specRepository.upsert(spec.copy(originalMarginPerLot = margin.initialMargin, marginDate = margin.date))
                changes += FuturesMarginChange(spec.code, spec.originalMarginPerLot, margin.initialMargin, margin.date)
            }
        }
        return FuturesMarginRefreshResult(
            changes = changes,
            failed = failed,
            error = errors.takeIf { it.isNotEmpty() }?.joinToString("；", prefix = "抓不到期交所保證金：")
        )
    }

    private fun find(spec: FuturesContractSpec, byTable: Map<TaifexMarginTable, Map<String, TaifexMargin>>): TaifexMargin? {
        val quoteCode = spec.quoteCode!!.trim().uppercase()
        val indexName = TaifexIndexFuturesNames.nameOf(quoteCode)
        return if (indexName != null) {
            byTable[TaifexMarginTable.INDEX_FUTURES]?.get(indexName)
        } else {
            byTable[TaifexMarginTable.STOCK_FUTURES_ETF]?.get(quoteCode)
        }
    }
}
