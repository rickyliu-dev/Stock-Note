package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.HedgeSymbolConfig
import com.example.stock.core.domain.hedge.HedgeSymbolConfigRepository
import com.example.stock.core.domain.hedge.calc.CheckpointEvaluator
import com.example.stock.core.domain.hedge.calc.CheckpointResetCalculator
import com.example.stock.core.domain.hedge.calc.ComboContractSelector
import com.example.stock.core.domain.hedge.calc.ExpiredPositionDetector
import com.example.stock.core.domain.hedge.calc.FuturesValuationCalculator
import com.example.stock.core.domain.hedge.calc.HedgeBaseCalculator
import com.example.stock.core.domain.hedge.calc.HedgeCashAccountCalculator
import com.example.stock.core.domain.hedge.calc.HedgeComboCalculator
import com.example.stock.core.domain.hedge.calc.HedgeFundingCalculator
import com.example.stock.core.domain.hedge.calc.HedgeLotsCalculator
import com.example.stock.core.domain.hedge.calc.HedgeRatioEvaluator
import com.example.stock.core.domain.hedge.calc.MaintenanceActionCalculator
import com.example.stock.core.domain.hedge.calc.MaintenanceEstimateCalculator
import com.example.stock.core.domain.hedge.calc.MaintenanceEvaluator
import com.example.stock.core.domain.hedge.calc.MarginTransferCalculator
import com.example.stock.core.domain.hedge.calc.ReferenceLotSelector
import com.example.stock.core.domain.hedge.calc.ReservePoolCalculator
import com.example.stock.core.domain.hedge.calc.ShortNotionalCalculator
import com.example.stock.core.domain.hedge.calc.TargetLotsCalculator
import com.example.stock.core.domain.hedge.model.CheckpointStatus
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesEquityDrivers
import com.example.stock.core.domain.hedge.model.FuturesExposure
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.model.FuturesPriceSource
import com.example.stock.core.domain.hedge.model.FuturesQuote
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.HedgeBandStatus
import com.example.stock.core.domain.hedge.model.HedgeCashAccountRow
import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.model.RebalanceRecord
import com.example.stock.core.domain.hedge.model.ReferenceLot
import com.example.stock.core.domain.hedge.model.ReservePoolClaims
import com.example.stock.core.domain.hedge.model.SpotHolding
import com.example.stock.core.domain.hedge.model.SpotTrade
import com.example.stock.core.domain.hedge.model.TargetLots
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import com.example.stock.core.domain.hedge.repository.FuturesManualPriceRepository
import com.example.stock.core.domain.hedge.repository.FuturesPositionRepository
import com.example.stock.core.domain.hedge.repository.FuturesQuoteRepository
import com.example.stock.core.domain.hedge.repository.HedgeCashAccountConfigRepository
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.HedgeRulesRepository
import com.example.stock.core.domain.hedge.repository.MarginRecordRepository
import com.example.stock.core.domain.hedge.repository.RebalanceRecordRepository
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * 週檢視頁的全部資料（避險功能架構第七節、8.1）。
 *
 * 核心與 hedge 是兩個資料庫，不能 JOIN，所以各自取 Flow 後用 combine 合併，
 * 再呼叫 calc/ 的純計算。任何一個來源變動都會重新輸出。
 */
class ObserveHedgeOverviewUseCase @Inject constructor(
    private val spotHoldingsSource: SpotHoldingsSource,
    private val configRepository: HedgeSymbolConfigRepository,
    private val positionRepository: FuturesPositionRepository,
    private val specRepository: FuturesContractSpecRepository,
    private val manualPriceRepository: FuturesManualPriceRepository,
    private val rulesRepository: HedgeRulesRepository,
    private val marginRecordRepository: MarginRecordRepository,
    private val rebalanceRecordRepository: RebalanceRecordRepository,
    private val futuresQuoteRepository: FuturesQuoteRepository,
    private val clock: HedgeClock,
    private val cashAccountConfigRepository: HedgeCashAccountConfigRepository,
    private val observeEquityDrivers: ObserveFuturesEquityDriversUseCase,
    private val observeReservePoolClaims: ObserveReservePoolClaimsUseCase
) {

    operator fun invoke(): Flow<HedgeOverview> {
        // combine 一次最多帶 5 個有型別的 Flow，所以分成三組再合併
        val spotFlow = combine(
            spotHoldingsSource.observeHoldings(),
            configRepository.getAllConfigs(),
            spotHoldingsSource.observeTrades()
        ) { holdings, configs, trades ->
            SpotInputs(
                baseValue = HedgeBaseCalculator.calculate(holdings, configs),
                holdings = holdings,
                // 卡 55：實際市值（不乘權重）與交易明細，給檢查點的增加金額用
                actualMarketValue = CheckpointResetCalculator.actualMarketValue(holdings, configs),
                configs = configs,
                trades = trades
            )
        }

        val futuresFlow = combine(
            positionRepository.observeAll(),
            specRepository.observeAll(),
            manualPriceRepository.observeAll(),
            spotHoldingsSource.observeQuotePrices(),
            futuresQuoteRepository.observeAll()
        ) { positions, specs, manualPrices, quotePrices, autoQuotes ->
            FuturesInputs(
                openValuations = FuturesValuationCalculator.valuate(
                    positions.filter { it.isOpen }, specs, manualPrices, quotePrices, autoQuotes
                ),
                specs = specs,
                quotePrices = quotePrices,
                quotes = autoQuotes
            )
        }

        // 卡 29：參與避險的現金帳戶
        val cashAccountsFlow = combine(
            spotHoldingsSource.observeAccounts(),
            spotHoldingsSource.observeCashBalances(),
            cashAccountConfigRepository.observeAll()
        ) { accounts, balances, configs ->
            HedgeCashAccountCalculator.rows(accounts, balances, configs)
        }

        val recordsFlow = combine(
            rulesRepository.observe(),
            marginRecordRepository.observeAll(),
            rebalanceRecordRepository.observeAll(),
            cashAccountsFlow
        ) { rules, marginRecords, rebalanceRecords, cashAccounts ->
            RecordInputs(rules, marginRecords.firstOrNull(), rebalanceRecords.firstOrNull(), cashAccounts)
        }

        return combine(
            spotFlow, futuresFlow, recordsFlow, observeEquityDrivers(), observeReservePoolClaims()
        ) { spot, futures, records, drivers, claims ->
            build(spot, futures, records, drivers, claims)
        }
    }

    private fun build(
        spot: SpotInputs,
        futures: FuturesInputs,
        records: RecordInputs,
        drivers: FuturesEquityDrivers,
        claims: ReservePoolClaims
    ): HedgeOverview {
        val baseValue = spot.baseValue
        val rules = records.rules
        val today = clock.today()

        // 契約設定找不到的部位不計入名目，另外列出來讓畫面提示
        val computable = futures.openValuations.filter { !it.isUncomputable }
        val uncomputable = futures.openValuations.filter { it.isUncomputable }.map { it.position }

        val exposures = computable.mapNotNull { valuation ->
            val spec = valuation.spec ?: return@mapNotNull null
            val price = valuation.price ?: return@mapNotNull null
            FuturesExposure(valuation.position.side, valuation.position.lots, price.priceTimes100, spec.multiplier)
        }
        val notional = ShortNotionalCalculator.calculate(exposures)

        // 雜項 20：口數只在同一個契約內相減；別的契約的多單另外列出，名目照樣算進淨額
        val netShortLots = HedgeLotsCalculator.netShortLots(computable)

        val ratio = HedgeRatioEvaluator.evaluate(notional.net, baseValue, rules)
        // 架構 6.4：只看空單有幾種契約。別的契約的鎖利多單不算「多種契約」，它的名目由其他淨名目計入建議口數（雜項 20）
        val hasMultipleContracts = computable
            .filter { it.position.side == FuturesSide.SHORT }
            .map { it.position.contractCode }
            .distinct().size > 1

        val checkpoint = CheckpointEvaluator.evaluate(
            currentBase = baseValue,
            lastRebalanceBase = records.latestRebalance?.weightedBaseValue,
            openContractMonths = futures.openValuations.map { it.position.contractMonth },
            today = today,
            rules = rules,
            lastRebalanceDate = records.latestRebalance?.date
        )

        val latestMargin = records.latestMargin
        // 2026-12-23：輸入之後記的出入金直接加減，維持率、可出金、參考動作、備用金池都用這個
        val marginTransferChange = latestMargin?.let { MarginTransferCalculator.changeSince(it, drivers.transfers) } ?: 0L
        val currentMargin = latestMargin?.let { it.copy(equity = it.equity + marginTransferChange) }
        val maintenance = currentMargin?.let {
            MaintenanceEvaluator.evaluate(it.equity, it.originalMarginTotal, rules)
        }
        // 2026-12-17：估算維持率多算損益變化，只當參考
        val defaultOriginalMargin = defaultOriginalMarginTotal(computable)
        val maintenanceEstimate = latestMargin?.let {
            MaintenanceEstimateCalculator.estimate(it, drivers, defaultOriginalMargin, rules)
        }
        val reference = if (hasMultipleContracts) {
            null
        } else {
            ReferenceLotSelector.select(computable, futures.specs, futures.quotePrices, rules)
        }
        // 其他淨名目：參考契約那幾口以外的部位（例如別的契約的鎖利多單）貢獻的名目
        val otherNetNotional = reference?.let {
            HedgeLotsCalculator.otherNetNotional(notional.grossShort, notional.grossLong, netShortLots, it.notionalPerLot)
        }
        val targetLots = targetLots(
            baseValue = baseValue,
            netShortLots = netShortLots,
            otherNetNotional = otherNetNotional ?: BigDecimal.ZERO,
            status = ratio.status,
            reached = checkpoint.status is CheckpointStatus.Reached,
            reference = reference,
            rules = rules
        )

        // 雜項 23：多契約候選組合，和建議口數一樣只在「到檢查點、比例在區間外」時才算
        val comboContracts = ComboContractSelector.select(
            computable, futures.specs, futures.quotes, futures.quotePrices, today
        )
        val combos = if (checkpoint.status is CheckpointStatus.Reached && isOutOfBand(ratio.status)) {
            HedgeComboCalculator.calculate(
                baseValue = baseValue,
                currentNetNotional = BigDecimal(notional.grossShort - notional.grossLong),
                contracts = comboContracts,
                rules = rules
            )
        } else {
            emptyList()
        }

        // 卡 29：備用金池一直都算；建議要加空時多算加空資金
        val addLots = if (targetLots != null && targetLots.lotsDiff > 0L && reference != null) targetLots.lotsDiff else 0L
        val reservePool = ReservePoolCalculator.calculate(
            cashTotal = HedgeCashAccountCalculator.cashTotal(records.cashAccounts),
            baseValue = baseValue,
            latestMargin = currentMargin,
            netShortNotional = notional.net,
            holdings = spot.holdings,
            rules = rules,
            hasCashAccount = records.cashAccounts.any { it.included },
            suggestedAddLots = addLots,
            marginPerLot = reference?.spec?.originalMarginPerLot ?: 0L,
            claims = claims
        )

        // 卡 54：維持率參考動作（≥ 出金門檻出金、< 下限補回），現金用備用金池的現金合計
        val maintenanceAction = currentMargin?.let {
            MaintenanceActionCalculator.calculate(
                equity = it.equity,
                originalMarginTotal = it.originalMarginTotal,
                cashTotal = reservePool.cashTotal,
                sellSymbolValue = HedgeFundingCalculator.sellSymbolMarketValue(spot.holdings, rules.sellSymbol),
                rules = rules
            )
        }

        // 卡 55：到檢查點時算增加金額與建議賣出（設計原則 4：未到檢查點不顯示）
        val latestRebalance = records.latestRebalance
        val checkpointReset = if (checkpoint.status is CheckpointStatus.Reached && latestRebalance != null) {
            CheckpointResetCalculator.calculate(
                lastActualMarketValue = latestRebalance.actualMarketValue,
                actualMarketValue = spot.actualMarketValue,
                period = CheckpointResetCalculator.periodTrades(spot.trades, spot.configs, latestRebalance.date, today),
                reachedTarget = reservePool.reachedTarget,
                sellSymbolValue = HedgeFundingCalculator.sellSymbolMarketValue(spot.holdings, rules.sellSymbol),
                // 已確認 6：目前未平倉部位 × 每口原始保證金；沒有部位時 0
                originalMarginTotal = if (computable.isEmpty()) 0L else defaultOriginalMarginTotal(computable),
                equity = currentMargin?.equity,
                rules = rules
            )
        } else {
            null
        }

        return HedgeOverview(
            today = today,
            rules = rules,
            baseValue = baseValue,
            notional = notional,
            netShortLots = netShortLots,
            unmatchedLongs = HedgeLotsCalculator.unmatchedLongs(computable),
            ratio = ratio,
            openValuations = futures.openValuations,
            uncomputablePositions = uncomputable,
            // 雜項 21：已過結算日仍未平倉的只提示，不排除計算
            expiredOpenPositions = ExpiredPositionDetector.expired(futures.openValuations.map { it.position }, today),
            hasPositionWithoutPrice = computable.any { it.price?.source == FuturesPriceSource.OPEN_PRICE },
            hasMultipleContracts = hasMultipleContracts,
            latestMargin = latestMargin,
            marginTransferChange = marginTransferChange,
            maintenance = maintenance,
            maintenanceAction = maintenanceAction,
            maintenanceEstimate = maintenanceEstimate,
            defaultOriginalMarginTotal = defaultOriginalMargin,
            latestRebalance = records.latestRebalance,
            checkpoint = checkpoint,
            targetLots = targetLots,
            reservePool = reservePool,
            notionalPerLot = reference?.notionalPerLot,
            referenceContractCode = reference?.spec?.code,
            combos = combos,
            comboContracts = comboContracts,
            otherNetNotional = otherNetNotional,
            actualMarketValue = spot.actualMarketValue,
            referenceShortPriceTimes100 = referenceShortPrice(computable, hasMultipleContracts),
            checkpointReset = checkpointReset
        )
    }

    /**
     * 卡 55 已確認 3：參考契約（月份最遠的空單，同 [ReferenceLotSelector]）當下的現價 ×100。
     * 多種契約的空單並存、沒有空單或沒有現價時 null（不用預設契約的 proxy 估價）。
     */
    private fun referenceShortPrice(computable: List<FuturesPositionValuation>, hasMultipleContracts: Boolean): Long? {
        if (hasMultipleContracts) return null
        return computable
            .filter { it.position.side == FuturesSide.SHORT }
            .maxWithOrNull(compareBy<FuturesPositionValuation>({ it.position.contractMonth }, { it.position.id }))
            ?.price?.priceTimes100
    }

    /** Σ 口數 × 每口原始保證金；沒有部位，或有契約還沒輸入每口原始保證金時不帶入（null） */
    private fun defaultOriginalMarginTotal(computable: List<FuturesPositionValuation>): Long? {
        if (computable.isEmpty()) return null
        var total = 0L
        for (valuation in computable) {
            val marginPerLot = valuation.spec?.originalMarginPerLot ?: return null
            if (marginPerLot <= 0L) return null
            total += valuation.position.lots * marginPerLot
        }
        return total
    }

    /**
     * 建議口數只在「到檢查點、比例在區間外、只有一種契約」時才給（避險功能架構 6.4、8.1）。
     * 無空單（NO_SHORT）也算在區間外。
     */
    private fun targetLots(
        baseValue: Long,
        netShortLots: Long,
        otherNetNotional: BigDecimal,
        status: HedgeBandStatus,
        reached: Boolean,
        reference: ReferenceLot?,
        rules: HedgeRules
    ): TargetLots? {
        if (!reached || !isOutOfBand(status) || reference == null) return null
        return TargetLotsCalculator.calculate(baseValue, reference.notionalPerLot, netShortLots, rules.targetBp, otherNetNotional)
    }

    /** 比例在區間外（無空單也算） */
    private fun isOutOfBand(status: HedgeBandStatus): Boolean =
        status == HedgeBandStatus.BELOW ||
            status == HedgeBandStatus.ABOVE ||
            status == HedgeBandStatus.NO_SHORT

    private data class SpotInputs(
        val baseValue: Long,
        val holdings: List<SpotHolding>,
        val actualMarketValue: Long,
        val configs: List<HedgeSymbolConfig>,
        val trades: List<SpotTrade>
    )

    private data class FuturesInputs(
        val openValuations: List<FuturesPositionValuation>,
        val specs: List<FuturesContractSpec>,
        val quotePrices: Map<String, BigDecimal>,
        val quotes: List<FuturesQuote>
    )

    private data class RecordInputs(
        val rules: HedgeRules,
        val latestMargin: MarginRecord?,
        val latestRebalance: RebalanceRecord?,
        val cashAccounts: List<HedgeCashAccountRow>
    )
}
