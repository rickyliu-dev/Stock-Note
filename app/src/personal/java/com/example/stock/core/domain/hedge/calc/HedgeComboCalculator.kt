package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.ComboContract
import com.example.stock.core.domain.hedge.model.ComboLeg
import com.example.stock.core.domain.hedge.model.HedgeCombo
import com.example.stock.core.domain.hedge.model.HedgeRules
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 多契約的候選組合（雜項 23，避險功能架構 6.4）。
 *
 * 規則（2026-12-06／07 確認）：
 * - 只調整空單（加空、減空），多單照常算進目前淨名目；減空不能超過該契約持有的空單口數。
 * - 只列調整後比例落在區間內（lowerBandBp ≤ 比例 ≤ upperBandBp，和 HedgeRatioEvaluator 一樣含邊界）的組合；沒有就回傳空清單。
 * - 依總口數由少到多；總口數一樣時離目標比例近的優先；再一樣時用到的契約少的優先。最多 [maxResults] 個。
 */
object HedgeComboCalculator {

    private const val RATIO_SCALE = 10

    /** 單一契約最多加空幾口（避免異常資料讓搜尋爆炸） */
    private const val MAX_ADD_LOTS = 200L

    /**
     * @param currentNetNotional 目前淨空單名目 = 空單名目 − 多單名目（不截斷成 0）
     */
    fun calculate(
        baseValue: Long,
        currentNetNotional: BigDecimal,
        contracts: List<ComboContract>,
        rules: HedgeRules,
        maxResults: Int = 3
    ): List<HedgeCombo> {
        if (baseValue <= 0L || maxResults <= 0) return emptyList()
        val usable = contracts
            .filter { it.notionalPerLot.signum() > 0 && it.heldShortLots >= 0L }
            .sortedWith(compareByDescending<ComboContract> { it.notionalPerLot }.thenBy { it.contractCode })
        if (usable.isEmpty()) return emptyList()

        val base = BigDecimal(baseValue)
        val lower = base.multiply(BigDecimal(rules.lowerBandBp)).movePointLeft(4)
        val upper = base.multiply(BigDecimal(rules.upperBandBp)).movePointLeft(4)
        val target = base.multiply(BigDecimal(rules.targetBp)).movePointLeft(4)
        // 其他契約全部減空最多能減掉的名目，用來限制每個契約加空的上限
        val totalReducible = usable.fold(BigDecimal.ZERO) { acc, c ->
            acc.add(c.notionalPerLot.multiply(BigDecimal(c.heldShortLots)))
        }

        val found = mutableListOf<Candidate>()
        val changes = LongArray(usable.size)

        fun search(index: Int, notional: BigDecimal) {
            val contract = usable[index]
            val perLot = contract.notionalPerLot
            if (index == usable.lastIndex) {
                // 最後一個契約：落在區間內的口數是一段連續範圍，直接算出來
                val low = lower.subtract(notional).divide(perLot, 0, RoundingMode.CEILING).toLong()
                val high = upper.subtract(notional).divide(perLot, 0, RoundingMode.FLOOR).toLong()
                val from = maxOf(low, -contract.heldShortLots)
                val to = minOf(high, MAX_ADD_LOTS)
                for (change in from..to) {
                    changes[index] = change
                    if (changes.any { it != 0L }) {
                        found += Candidate(changes.copyOf(), notional.add(perLot.multiply(BigDecimal(change))))
                    }
                }
                changes[index] = 0L
                return
            }
            val othersReducible = totalReducible.subtract(perLot.multiply(BigDecimal(contract.heldShortLots)))
            val maxAdd = upper.subtract(currentNetNotional).add(othersReducible)
                .divide(perLot, 0, RoundingMode.FLOOR).toLong()
                .coerceIn(0L, MAX_ADD_LOTS)
            for (change in -contract.heldShortLots..maxAdd) {
                changes[index] = change
                search(index + 1, notional.add(perLot.multiply(BigDecimal(change))))
            }
            changes[index] = 0L
        }
        search(0, currentNetNotional)

        return found
            .sortedWith(
                compareBy<Candidate>({ it.totalLots }, { it.notionalAfter.subtract(target).abs() }, { it.legCount })
            )
            .take(maxResults)
            .map { it.toCombo(usable, base) }
    }

    private class Candidate(val changes: LongArray, val notionalAfter: BigDecimal) {
        val totalLots: Long = changes.sumOf { kotlin.math.abs(it) }
        val legCount: Int = changes.count { it != 0L }

        fun toCombo(contracts: List<ComboContract>, base: BigDecimal): HedgeCombo {
            val legs = contracts.indices
                .filter { changes[it] != 0L }
                .map { ComboLeg(contracts[it].contractCode, changes[it]) }
            val adds = contracts.indices.filter { changes[it] > 0L }
            val marginRequired = if (adds.any { contracts[it].marginPerLot <= 0L }) {
                null
            } else {
                adds.sumOf { changes[it] * contracts[it].marginPerLot }
            }
            return HedgeCombo(
                legs = legs,
                totalLots = totalLots,
                notionalAfter = notionalAfter,
                ratioAfter = notionalAfter.max(BigDecimal.ZERO).divide(base, RATIO_SCALE, RoundingMode.HALF_UP),
                marginRequired = marginRequired
            )
        }
    }
}
