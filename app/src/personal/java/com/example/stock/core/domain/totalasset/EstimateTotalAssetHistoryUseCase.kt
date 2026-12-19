package com.example.stock.core.domain.totalasset

import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtRepository
import com.example.stock.core.domain.hedge.model.FuturesCashTransfer
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.repository.FuturesCashTransferRepository
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import com.example.stock.core.domain.hedge.repository.FuturesPositionRepository
import com.example.stock.core.domain.hedge.repository.OptionSpreadRepository
import com.example.stock.core.domain.market.MarketDataRepository
import com.example.stock.core.domain.model.AssetSnapshot
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapLatest
import kotlinx.datetime.LocalDate

/**
 * 整體資產往前推估（2026-12-19）：第一筆真實紀錄以前的日子，用帳戶走勢、負債紀錄和期貨紀錄算出估算點。
 * 不存資料庫，每次打開頁面算；改了交易或期貨紀錄，估算點跟著變。算法見 [TotalAssetBackfillCalculator]。
 *
 * 0050 收盤從核心的盤後資料讀（手機快取優先，沒有才讀後端）；查過的記在這個物件裡，同一頁不重查。
 */
class EstimateTotalAssetHistoryUseCase @Inject constructor(
    private val repository: TotalAssetRepository,
    private val observeMultiAccountTrend: ObserveMultiAccountTrendUseCase,
    private val positionRepository: FuturesPositionRepository,
    private val specRepository: FuturesContractSpecRepository,
    private val optionSpreadRepository: OptionSpreadRepository,
    private val transferRepository: FuturesCashTransferRepository,
    private val debtRepository: DebtRepository,
    private val marketDataRepository: MarketDataRepository
) {

    private val closeCache = mutableMapOf<Pair<String, LocalDate>, BigDecimal?>()

    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(accountIds: Flow<Set<Long>>): Flow<List<TotalAssetSnapshot>> {
        val trend = accountIds.flatMapLatest { ids -> observeMultiAccountTrend(ids) }
        val futures = combine(
            positionRepository.observeAll(),
            specRepository.observeAll(),
            optionSpreadRepository.observeAll(),
            transferRepository.observeAll()
        ) { positions, specs, spreads, transfers -> FuturesRecords(positions, specs, spreads, transfers) }

        return combine(repository.observeSnapshots(), trend, futures, debtRepository.observeAll()) { snapshots, points, records, debts ->
            Inputs(snapshots, points, records, debts)
        }.mapLatest { inputs -> estimate(inputs) }
    }

    private suspend fun estimate(inputs: Inputs): List<TotalAssetSnapshot> {
        val anchor = inputs.snapshots.minByOrNull { it.date } ?: return emptyList()
        val records = inputs.records
        val start = TotalAssetBackfillCalculator.futuresStartDate(records.positions, records.transfers)
        val dates = TotalAssetBackfillCalculator.estimateDates(inputs.trend, anchor.date, start).map { it.first }
        if (dates.isEmpty()) return emptyList()

        val needed = TotalAssetBackfillCalculator.closesNeeded(dates, anchor.date, records.positions, records.specs)
        for (key in needed) {
            if (key in closeCache) continue
            // 讀失敗（網路）不記，下次再試；那天沒有收盤（null）就記起來
            loadClose(key.first, key.second).onSuccess { closeCache[key] = it }
        }
        return TotalAssetBackfillCalculator.estimate(
            anchor = anchor,
            trend = inputs.trend,
            positions = records.positions,
            specs = records.specs,
            spreads = records.spreads,
            transfers = records.transfers,
            debts = inputs.debts,
            closeOf = { symbol, date -> closeCache[symbol to date] }
        )
    }

    /** 查不到收盤（網路錯誤、那天沒有資料）時那天的估算點就不畫 */
    private suspend fun loadClose(symbol: String, date: LocalDate): Result<BigDecimal?> =
        try {
            Result.success(marketDataRepository.closeOnOrBefore(date, symbol)?.close)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    private data class FuturesRecords(
        val positions: List<FuturesPosition>,
        val specs: List<FuturesContractSpec>,
        val spreads: List<OptionSpread>,
        val transfers: List<FuturesCashTransfer>
    )

    private data class Inputs(
        val snapshots: List<TotalAssetSnapshot>,
        val trend: List<AssetSnapshot>,
        val records: FuturesRecords,
        val debts: List<DebtRecord>
    )
}
