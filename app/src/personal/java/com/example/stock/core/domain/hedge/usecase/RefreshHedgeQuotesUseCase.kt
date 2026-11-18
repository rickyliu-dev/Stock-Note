package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.QuoteRefreshResult
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import com.example.stock.core.domain.hedge.repository.SpotQuoteRefresher
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 更新避險需要的全部現貨報價（雜項 9）：
 * 所有帳戶有持股的代號（不論有沒有勾選，標的設定頁也要顯示加權市值），加上契約設定的 proxySymbol（SRF → 0050）。
 *
 * 只在使用者按下「更新報價」時執行，不自動更新（維持「每週開一次、手動更新」）。
 */
class RefreshHedgeQuotesUseCase @Inject constructor(
    private val spotHoldingsSource: SpotHoldingsSource,
    private val specRepository: FuturesContractSpecRepository,
    private val quoteRefresher: SpotQuoteRefresher
) {

    suspend operator fun invoke(): QuoteRefreshResult {
        val holdingSymbols = spotHoldingsSource.observeHoldings().first().map { it.symbol }
        val proxySymbols = specRepository.observeAll().first().mapNotNull { it.proxySymbol }
        val symbols = (holdingSymbols + proxySymbols)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()

        if (symbols.isEmpty()) return QuoteRefreshResult(emptyList(), emptyList())

        val failed = quoteRefresher.refresh(symbols)
        return QuoteRefreshResult(
            requestedSymbols = symbols,
            failedSymbols = symbols.filter { it in failed }
        )
    }
}
