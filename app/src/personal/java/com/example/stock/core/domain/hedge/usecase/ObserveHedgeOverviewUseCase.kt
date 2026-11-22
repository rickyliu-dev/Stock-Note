package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.HedgeSymbolConfigRepository
import com.example.stock.core.domain.hedge.calc.CheckpointEvaluator
import com.example.stock.core.domain.hedge.calc.FuturesValuationCalculator
import com.example.stock.core.domain.hedge.calc.HedgeBaseCalculator
import com.example.stock.core.domain.hedge.calc.HedgeCashAccountCalculator
import com.example.stock.core.domain.hedge.calc.HedgeRatioEvaluator
import com.example.stock.core.domain.hedge.calc.MaintenanceEvaluator
import com.example.stock.core.domain.hedge.calc.ReservePoolCalculator
import com.example.stock.core.domain.hedge.calc.ShortNotionalCalculator
import com.example.stock.core.domain.hedge.calc.TargetLotsCalculator
import com.example.stock.core.domain.hedge.model.CheckpointStatus
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesExposure
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.model.FuturesPriceSource
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.HedgeBandStatus
import com.example.stock.core.domain.hedge.model.HedgeCashAccountRow
import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.model.RebalanceRecord
import com.example.stock.core.domain.hedge.model.SpotHolding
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
    private val cashAccountConfigRepository: HedgeCashAccountConfigRepository
) {

    operator fun invoke(): Flow<HedgeOverview> {
        // combine 一次最多帶 5 個有型別的 Flow，所以分成三組再合併
        val spotFlow = combine(
            spotHoldingsSource.observeHoldings(),
            configRepository.getAllConfigs()
        ) { holdings, configs ->
            SpotInputs(baseValue = HedgeBaseCalculator.calculate(holdings, configs), holdings = holdings)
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
                quotePrices = quotePrices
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

        return combine(spotFlow, futuresFlow, recordsFlow) { spot, futures, records ->
            build(spot, futures, records)
        }
    }

    private fun build(spot: SpotInputs, futures: FuturesInputs, records: RecordInputs): HedgeOverview {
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

        val shortLots = computable.filter { it.position.side == FuturesSide.SHORT }.sumOf { it.position.lots }
        val longLots = computable.filter { it.position.side == FuturesSide.LONG }.sumOf { it.position.lots }
        val netShortLots = maxOf(0L, shortLots - longLots)

        val ratio = HedgeRatioEvaluator.evaluate(notional.net, baseValue, rules)
        // 架構 6.4：只看空單。鎖利用的多單即使是別的契約，也不影響建議口數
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
        val maintenance = latestMargin?.let {
            MaintenanceEvaluator.evaluate(it.equity, it.originalMarginTotal, rules)
        }
        val reference = if (hasMultipleContracts) null else referenceLot(computable, futures, rules)
        val targetLots = targetLots(
            baseValue = baseValue,
            netShortLots = netShortLots,
            status = ratio.status,
            reached = checkpoint.status is CheckpointStatus.Reached,
            reference = reference,
            rules = rules
        )

        // 卡 29：備用金池一直都算；建議要加空時多算加空資金
        val addLots = if (targetLots != null && targetLots.lotsDiff > 0L && reference != null) targetLots.lotsDiff else 0L
        val reservePool = ReservePoolCalculator.calculate(
            cashTotal = HedgeCashAccountCalculator.cashTotal(records.cashAccounts),
            latestMargin = latestMargin,
            netShortNotional = notional.net,
            holdings = spot.holdings,
            rules = rules,
            hasCashAccount = records.cashAccounts.any { it.included },
            suggestedAddLots = addLots,
            marginPerLot = reference?.spec?.originalMarginPerLot ?: 0L
        )

        return HedgeOverview(
            today = today,
            rules = rules,
            baseValue = baseValue,
            notional = notional,
            netShortLots = netShortLots,
            ratio = ratio,
            openValuations = futures.openValuations,
            uncomputablePositions = uncomputable,
            hasPositionWithoutPrice = computable.any { it.price?.source == FuturesPriceSource.OPEN_PRICE },
            hasMultipleContracts = hasMultipleContracts,
            latestMargin = latestMargin,
            maintenance = maintenance,
            defaultOriginalMarginTotal = defaultOriginalMarginTotal(computable),
            latestRebalance = records.latestRebalance,
            checkpoint = checkpoint,
            targetLots = targetLots,
            reservePool = reservePool,
            notionalPerLot = reference?.notionalPerLot
        )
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
        status: HedgeBandStatus,
        reached: Boolean,
        reference: ReferenceLot?,
        rules: HedgeRules
    ): TargetLots? {
        val outOfBand = status == HedgeBandStatus.BELOW ||
            status == HedgeBandStatus.ABOVE ||
            status == HedgeBandStatus.NO_SHORT
        if (!reached || !outOfBand || reference == null) return null
        return TargetLotsCalculator.calculate(baseValue, reference.notionalPerLot, netShortLots, rules.targetBp)
    }

    /**
     * 每口名目 = 現價 × 契約乘數。
     * 有空單：用月份最遠的那筆空單的現價（之後要加減的通常是它）。
     * 完全沒有部位：用 defaultContractCode 的契約，現價只能靠 proxy 現貨報價，沒有就不給建議。
     * 同時回傳契約設定，資金試算要用它的每口原始保證金。
     */
    private fun referenceLot(
        computable: List<FuturesPositionValuation>,
        futures: FuturesInputs,
        rules: HedgeRules
    ): ReferenceLot? {
        val referenceShort = computable
            .filter { it.position.side == FuturesSide.SHORT }
            .maxWithOrNull(
                compareBy<FuturesPositionValuation>({ it.position.contractMonth }, { it.position.id })
            )

        if (referenceShort != null) {
            val spec = referenceShort.spec ?: return null
            val price = referenceShort.price ?: return null
            return ReferenceLot(spec, ShortNotionalCalculator.notional(price.priceTimes100, spec.multiplier, 1L))
        }
        if (computable.isNotEmpty()) return null // 只有多單：不給建議

        val defaultSpec = futures.specs.firstOrNull { it.code == rules.defaultContractCode } ?: return null
        val proxyPrice = defaultSpec.proxySymbol?.let { futures.quotePrices[it] } ?: return null
        if (proxyPrice.signum() <= 0) return null
        return ReferenceLot(defaultSpec, proxyPrice.multiply(BigDecimal(defaultSpec.multiplier)))
    }

    /** 建議口數與資金試算用的「那一口」：哪個契約、每口名目多少 */
    private data class ReferenceLot(
        val spec: FuturesContractSpec,
        val notionalPerLot: BigDecimal
    )

    private data class SpotInputs(
        val baseValue: Long,
        val holdings: List<SpotHolding>
    )

    private data class FuturesInputs(
        val openValuations: List<FuturesPositionValuation>,
        val specs: List<FuturesContractSpec>,
        val quotePrices: Map<String, BigDecimal>
    )

    private data class RecordInputs(
        val rules: HedgeRules,
        val latestMargin: MarginRecord?,
        val latestRebalance: RebalanceRecord?,
        val cashAccounts: List<HedgeCashAccountRow>
    )
}
