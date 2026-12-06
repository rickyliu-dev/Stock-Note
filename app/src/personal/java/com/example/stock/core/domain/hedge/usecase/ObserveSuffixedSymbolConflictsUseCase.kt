package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.HedgeSymbolConfig
import com.example.stock.core.domain.hedge.HedgeSymbolConfigRepository
import com.example.stock.core.domain.hedge.model.SpotAccount
import com.example.stock.core.domain.hedge.model.SuffixedSymbolConflict
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import com.example.stock.core.domain.quote.TwSymbol
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * 找出還留著帶後綴代號的避險設定，週檢視頁用來詢問要保留哪一筆（雜項 19）。
 * 依帳戶清單的順序、同帳戶依代號排序；帳戶已被刪除的設定不列出。
 */
class ObserveSuffixedSymbolConflictsUseCase @Inject constructor(
    private val spotHoldingsSource: SpotHoldingsSource,
    private val configRepository: HedgeSymbolConfigRepository
) {

    operator fun invoke(): Flow<List<SuffixedSymbolConflict>> = combine(
        spotHoldingsSource.observeAccounts(),
        configRepository.getAllConfigs()
    ) { accounts, configs -> find(accounts, configs) }

    private fun find(accounts: List<SpotAccount>, configs: List<HedgeSymbolConfig>): List<SuffixedSymbolConflict> {
        val configsByAccount = configs.groupBy { it.accountId }
        return accounts.flatMap { account ->
            configsByAccount[account.id].orEmpty()
                .mapNotNull { config -> TwSymbol.code(config.symbol)?.let { code -> code to config } }
                .groupBy({ it.first }, { it.second })
                .filterValues { options -> options.any { it.symbol != TwSymbol.code(it.symbol) } }
                .toSortedMap()
                .map { (code, options) ->
                    SuffixedSymbolConflict(account.id, account.name, code, options.sortedBy { it.symbol })
                }
        }
    }
}
