package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.Checkpoint
import com.example.stock.core.domain.hedge.model.CheckpointStatus
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.RebalanceReason
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/**
 * 檢查點判斷（避險功能架構 6.5）。可以動口數的時機只有兩種：
 * - 市值變動：|目前避險基礎 − 上次再平衡的基礎| ÷ 上次的值 達到觸發幅度（等於也算）
 * - 結算：今天落在「最近到期的未平倉契約」結算日所在那一週的週一到結算日當天，
 *   而且這個結算週內還沒有記錄過再平衡（記錄過就算本週已處理，2026-11-17 決定）
 *
 * 「今天」由參數傳入，不在這裡取系統時間。
 */
object CheckpointEvaluator {

    private val BP_SCALE = BigInteger.valueOf(10_000L)
    private const val CHANGE_SCALE = 10

    /**
     * @param lastRebalanceBase 最新一筆再平衡紀錄的避險基礎；還沒有紀錄時為 null
     * @param openContractMonths 未平倉部位的契約月份（yyyyMM），可重複
     * @param lastRebalanceDate 最新一筆再平衡紀錄的日期；落在這個結算週內代表本週已處理過，不再因結算觸發
     */
    fun evaluate(
        currentBase: Long,
        lastRebalanceBase: Long?,
        openContractMonths: Collection<String>,
        today: LocalDate,
        rules: HedgeRules,
        lastRebalanceDate: LocalDate? = null
    ): Checkpoint {
        // 最近到期的未平倉契約；結算日已過的不算
        val nextSettlement = openContractMonths
            .mapNotNull { SettlementDateCalculator.settlementDate(it) }
            .filter { it >= today }
            .minOrNull()
        val settlementWeekStart = nextSettlement?.let { SettlementDateCalculator.mondayOfWeek(it) }
        val inSettlementWeek = settlementWeekStart != null && today >= settlementWeekStart
        // 這個結算週內（週一到今天）已經記錄過再平衡：本週已處理，不要每天都再提醒一次
        val settlementHandled = inSettlementWeek &&
            lastRebalanceDate != null && lastRebalanceDate >= settlementWeekStart!!
        val settlementReached = inSettlementWeek && !settlementHandled
        val daysToSettlement = nextSettlement?.let { today.daysUntil(it) }

        val valueMoveReached = lastRebalanceBase != null &&
            isValueMoveReached(currentBase, lastRebalanceBase, rules.rebalanceTriggerBp)
        val baseChange = if (lastRebalanceBase != null && lastRebalanceBase > 0L) {
            BigDecimal(currentBase - lastRebalanceBase)
                .divide(BigDecimal(lastRebalanceBase), CHANGE_SCALE, RoundingMode.HALF_UP)
        } else {
            null
        }

        val status = when {
            lastRebalanceBase == null -> CheckpointStatus.NoBaseline
            valueMoveReached -> CheckpointStatus.Reached(RebalanceReason.VALUE_MOVE)
            settlementReached -> CheckpointStatus.Reached(RebalanceReason.SETTLEMENT)
            else -> CheckpointStatus.NotReached
        }

        return Checkpoint(
            status = status,
            baseChange = baseChange,
            valueMoveReached = valueMoveReached,
            settlementReached = settlementReached,
            settlementHandled = settlementHandled,
            nextSettlementDate = nextSettlement,
            daysToSettlement = daysToSettlement
        )
    }

    /** 整數比較，避免小數誤差：|now − last| × 10000 ≥ last × triggerBp */
    private fun isValueMoveReached(currentBase: Long, lastBase: Long, triggerBp: Long): Boolean {
        // 上次的基礎是 0 時沒有「變動百分比」可言：只要現在有基礎了就算到檢查點
        if (lastBase <= 0L) return currentBase > 0L
        val diff = BigInteger.valueOf(currentBase).subtract(BigInteger.valueOf(lastBase)).abs()
        return diff.multiply(BP_SCALE) >= BigInteger.valueOf(lastBase).multiply(BigInteger.valueOf(triggerBp))
    }
}
