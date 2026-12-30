package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.OptionRentOverviewBuilder
import com.example.stock.core.domain.hedge.model.OptionRentOverview
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.OptionIncomeTransferRepository
import com.example.stock.core.domain.hedge.repository.OptionRentConfigRepository
import com.example.stock.core.domain.hedge.repository.OptionReserveClearRepository
import com.example.stock.core.domain.hedge.repository.OptionSpreadRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * 選擇權收租頁的資料（卡 57）：價差、設定、可花／買回／捐款紀錄、虧損準備歸零紀錄，加上週檢視頁的長方名目（避險基礎 ＋ 未平倉期貨多單名目）與淨空單名目。
 * 兩個名目和週檢視頁用同一份計算，數字一致。
 */
class ObserveOptionRentUseCase @Inject constructor(
    private val spreadRepository: OptionSpreadRepository,
    private val configRepository: OptionRentConfigRepository,
    private val transferRepository: OptionIncomeTransferRepository,
    private val reserveClearRepository: OptionReserveClearRepository,
    private val observeHedgeOverview: ObserveHedgeOverviewUseCase,
    private val clock: HedgeClock
) {

    operator fun invoke(): Flow<OptionRentOverview> {
        // 長方名目撐 Call，淨空單名目撐 Put（2026-12-14 決定）
        val notionals = observeHedgeOverview()
            .map { (it.baseValue + it.notional.grossLong) to it.notional.net }
            .distinctUntilChanged()
        val records = combine(transferRepository.observeAll(), reserveClearRepository.observeAll()) { transfers, clears -> transfers to clears }
        return combine(
            spreadRepository.observeAll(),
            configRepository.observe(),
            records,
            notionals
        ) { spreads, config, (transfers, reserveClears), (long, short) ->
            OptionRentOverviewBuilder.build(spreads, config, transfers, long, short, clock.today().year, reserveClears)
        }
    }
}
