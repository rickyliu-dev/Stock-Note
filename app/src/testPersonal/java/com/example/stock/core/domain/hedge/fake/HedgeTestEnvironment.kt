package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.HedgeSymbolConfig
import com.example.stock.core.domain.hedge.model.FuturesManualPrice
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.SpotHolding
import com.example.stock.core.domain.hedge.usecase.ObserveFuturesEquityDriversUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeOverviewUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveReservePoolClaimsUseCase
import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/**
 * 把所有假的資料來源組在一起，並提供幾個常用的測試資料設定方法。
 * 每個測試各自 new 一個，彼此不共用狀態。
 */
class HedgeTestEnvironment {
    val spot = FakeSpotHoldingsSource()
    val configs = FakeHedgeSymbolConfigRepository()
    val positions = FakeFuturesPositionRepository()
    val specs = FakeFuturesContractSpecRepository()
    val manualPrices = FakeFuturesManualPriceRepository()
    val rules = FakeHedgeRulesRepository()
    val ratioPresets = FakeHedgeRatioPresetRepository()
    val withdrawPresets = FakeHedgeWithdrawPresetRepository()
    val marginRecords = FakeMarginRecordRepository()
    val rebalanceRecords = FakeRebalanceRecordRepository()
    val snapshots = FakeHedgeSnapshotRepository()
    val cashBalance = FakeHedgeCashBalanceRepository()
    val futuresQuotes = FakeFuturesQuoteRepository()
    val cashAccountConfigs = FakeHedgeCashAccountConfigRepository()
    val clock = FakeHedgeClock()
    val futuresTransfers = FakeFuturesCashTransferRepository()
    val optionSpreads = FakeOptionSpreadRepository()
    val optionConfig = FakeOptionRentConfigRepository()
    val optionTransfers = FakeOptionIncomeTransferRepository()

    /** 估算維持率用的累計損益與淨入金（2026-12-17） */
    val equityDrivers = ObserveFuturesEquityDriversUseCase(
        positionRepository = positions,
        specRepository = specs,
        manualPriceRepository = manualPrices,
        spotHoldingsSource = spot,
        futuresQuoteRepository = futuresQuotes,
        optionSpreadRepository = optionSpreads,
        transferRepository = futuresTransfers
    )

    val observeOverview = ObserveHedgeOverviewUseCase(
        spotHoldingsSource = spot,
        configRepository = configs,
        positionRepository = positions,
        specRepository = specs,
        manualPriceRepository = manualPrices,
        rulesRepository = rules,
        marginRecordRepository = marginRecords,
        rebalanceRecordRepository = rebalanceRecords,
        futuresQuoteRepository = futuresQuotes,
        clock = clock,
        cashAccountConfigRepository = cashAccountConfigs,
        observeEquityDrivers = equityDrivers,
        observeReservePoolClaims = ObserveReservePoolClaimsUseCase(optionSpreads, optionConfig, optionTransfers, clock)
    )

    /** 用「帳戶 1 持有 1 股、現價 = baseValue、權重 1、有勾選」組出指定的避險基礎 */
    fun setBaseValue(baseValue: Long) {
        spot.holdings.value = listOf(
            SpotHolding(
                accountId = 1L,
                symbol = "0050",
                name = "元大台灣50",
                shares = BigDecimal.ONE,
                price = BigDecimal(baseValue)
            )
        )
        configs.configs.value = listOf(
            HedgeSymbolConfig(accountId = 1L, symbol = "0050", includeInExposure = true, weightTimes100 = 100L)
        )
    }

    /** 新增一筆未平倉部位，預設是 202612 的 SRF 空單、進場價 102.50 */
    suspend fun addOpenPosition(
        lots: Long,
        side: FuturesSide = FuturesSide.SHORT,
        contractCode: String = "SRF",
        contractMonth: String = "202612",
        openPriceTimes100: Long = 10250L
    ): Long = positions.insert(
        FuturesPosition(
            contractCode = contractCode,
            contractMonth = contractMonth,
            side = side,
            lots = lots,
            openDate = LocalDate(2026, 11, 2),
            openPriceTimes100 = openPriceTimes100
        )
    )

    suspend fun setManualPrice(priceTimes100: Long, contractCode: String = "SRF", contractMonth: String = "202612") {
        manualPrices.upsert(FuturesManualPrice(contractCode, contractMonth, priceTimes100, clock.now()))
    }
}
