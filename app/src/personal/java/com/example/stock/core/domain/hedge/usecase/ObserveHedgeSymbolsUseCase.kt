package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.HedgeSymbolConfig
import com.example.stock.core.domain.hedge.HedgeSymbolConfigRepository
import com.example.stock.core.domain.hedge.calc.HedgeBaseCalculator
import com.example.stock.core.domain.hedge.model.HedgeSymbolGroup
import com.example.stock.core.domain.hedge.model.HedgeSymbolRow
import com.example.stock.core.domain.hedge.model.HedgeSymbols
import com.example.stock.core.domain.hedge.model.SpotAccount
import com.example.stock.core.domain.hedge.model.SpotHolding
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import java.math.BigDecimal
import java.math.RoundingMode
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * 避險標的設定頁的資料：核心各帳戶的持股 ＋ hedge.db 的設定，依帳戶分組。
 *
 * - 沒設定過的標的：顯示為不勾選、權重 1，不會自動寫入資料庫。
 * - 有設定但持股為 0：仍列在清單（hasHolding = false），可以刪除設定。
 * - 帳戶已被刪除的設定不列出（查詢以存在的帳戶為準）。
 * - 非新台幣帳戶的持股照樣列出，但不能勾選、不計入避險基礎（沒有匯率）。
 */
class ObserveHedgeSymbolsUseCase @Inject constructor(
    private val spotHoldingsSource: SpotHoldingsSource,
    private val configRepository: HedgeSymbolConfigRepository
) {

    operator fun invoke(): Flow<HedgeSymbols> = combine(
        spotHoldingsSource.observeAccounts(),
        spotHoldingsSource.observeHoldings(),
        configRepository.getAllConfigs()
    ) { accounts, holdings, configs ->
        build(accounts, holdings, configs)
    }

    private fun build(
        accounts: List<SpotAccount>,
        holdings: List<SpotHolding>,
        configs: List<HedgeSymbolConfig>
    ): HedgeSymbols {
        val holdingsByAccount = holdings.groupBy { it.accountId }
        val configsByAccount = configs.groupBy { it.accountId }

        val groups = accounts.mapNotNull { account ->
            val accountHoldings = holdingsByAccount[account.id].orEmpty().sortedBy { it.symbol }
            val accountConfigs = configsByAccount[account.id].orEmpty().associateBy { it.symbol }
            val heldSymbols = accountHoldings.map { it.symbol }.toSet()

            val heldRows = accountHoldings.map { holding ->
                val config = accountConfigs[holding.symbol]
                val weight = config?.weightTimes100 ?: HedgeSymbolConfig.DEFAULT_WEIGHT_TIMES_100
                HedgeSymbolRow(
                    accountId = account.id,
                    symbol = holding.symbol,
                    name = holding.name,
                    shares = holding.shares,
                    price = holding.price,
                    // 非新台幣帳戶不計入避險，舊的勾選（如果有）也顯示成沒勾
                    includeInExposure = account.isHedgeCurrency && (config?.includeInExposure ?: false),
                    weightTimes100 = weight,
                    weightedValue = HedgeBaseCalculator.weightedValue(holding, weight)
                        .setScale(0, RoundingMode.HALF_UP)
                        .toLong(),
                    isConfigured = config != null,
                    hasHolding = true,
                    currency = account.currency,
                    isHedgeCurrency = account.isHedgeCurrency
                )
            }

            // 有設定但已無持股
            val orphanRows = accountConfigs.values
                .filter { it.symbol !in heldSymbols }
                .sortedBy { it.symbol }
                .map { config ->
                    HedgeSymbolRow(
                        accountId = account.id,
                        symbol = config.symbol,
                        name = "",
                        shares = BigDecimal.ZERO,
                        price = BigDecimal.ZERO,
                        includeInExposure = account.isHedgeCurrency && config.includeInExposure,
                        weightTimes100 = config.weightTimes100,
                        weightedValue = 0L,
                        isConfigured = true,
                        hasHolding = false,
                        currency = account.currency,
                        isHedgeCurrency = account.isHedgeCurrency
                    )
                }

            val rows = heldRows + orphanRows
            if (rows.isEmpty()) null else HedgeSymbolGroup(account.id, account.name, rows)
        }

        return HedgeSymbols(
            groups = groups,
            baseValue = HedgeBaseCalculator.calculate(holdings, configs)
        )
    }
}
