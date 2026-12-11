package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.HedgeDisplayRounding
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.model.RebalanceReason
import com.example.stock.core.domain.hedge.model.RebalanceRecord
import com.example.stock.core.domain.hedge.repository.RebalanceRecordRepository
import java.math.BigDecimal
import java.math.RoundingMode
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 記錄一次再平衡：以「當下」的避險基礎、淨空單名目、比例寫入一筆紀錄，
 * 之後的市值變動就從這個基礎起算。
 *
 * 流程是「先到期貨部位頁把部位改好，再回來記錄」，所以 lotsAfter 直接用目前的口數。
 */
class RecordRebalanceUseCase @Inject constructor(
    private val observeHedgeOverview: ObserveHedgeOverviewUseCase,
    private val rebalanceRecordRepository: RebalanceRecordRepository
) {

    /**
     * @param lotsBefore 調整前的口數，由使用者填（和目前口數相同代表「檢查後不動」）
     * @throws HedgeInputException 還沒有避險基礎，或口數不合法
     */
    suspend operator fun invoke(reason: RebalanceReason, lotsBefore: Long, note: String = ""): Long {
        if (lotsBefore < 0L) throw HedgeInputException("調整前口數不可以是負數")

        val overview = observeHedgeOverview().first()
        if (overview.baseValue <= 0L) {
            throw HedgeInputException("還沒有勾選任何避險標的，沒有基礎可以記錄")
        }

        val ratioAfterBp = overview.ratio.ratio?.let { HedgeDisplayRounding.ratioToBp(it) } ?: 0L

        return rebalanceRecordRepository.add(
            RebalanceRecord(
                date = overview.today,
                reason = reason,
                weightedBaseValue = overview.baseValue,
                shortNotional = overview.notional.net,
                lotsBefore = lotsBefore,
                lotsAfter = overview.netShortLots,
                ratioBeforeBp = ratioBeforeBp(overview, lotsBefore, ratioAfterBp),
                ratioAfterBp = ratioAfterBp,
                note = note.trim(),
                // 卡 55：實際市值當下一次增加金額的起點；空單價位只記錄
                actualMarketValue = overview.actualMarketValue,
                shortPriceTimes100 = overview.referenceShortPriceTimes100
            )
        )
    }

    /**
     * 調整前的比例只能用「目前的每口名目」反推。
     * - 有參考契約（雜項 20）：max(0, 其他淨名目 ＋ 調整前口數 × 每口名目) ÷ 避險基礎；
     *   別的契約的鎖利多單在其他淨名目裡，不會被當成參考契約的口數。
     * - 沒有參考契約（多種契約的空單並存等）：目前名目 × 調整前口數 ÷ 目前口數 ÷ 避險基礎。
     * 目前口數是 0（全部平掉）時沒有每口名目可以反推，記成 null，不亂填數字。
     */
    private fun ratioBeforeBp(overview: HedgeOverview, lotsBefore: Long, ratioAfterBp: Long): Long? {
        val lotsAfter = overview.netShortLots
        val perLot = overview.notionalPerLot
        val other = overview.otherNetNotional
        return when {
            lotsBefore == lotsAfter -> ratioAfterBp
            lotsBefore == 0L -> 0L
            lotsAfter == 0L -> null
            perLot != null && other != null -> other
                .add(perLot.multiply(BigDecimal(lotsBefore)))
                .max(BigDecimal.ZERO)
                .multiply(BigDecimal(10_000))
                .divide(BigDecimal(overview.baseValue), 0, RoundingMode.HALF_UP)
                .toLong()
            else -> BigDecimal(overview.notional.net)
                .multiply(BigDecimal(lotsBefore))
                .multiply(BigDecimal(10_000))
                .divide(
                    BigDecimal(lotsAfter).multiply(BigDecimal(overview.baseValue)),
                    0,
                    RoundingMode.HALF_UP
                )
                .toLong()
        }
    }
}
