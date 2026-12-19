package com.example.stock.core.domain.hedge.decision

import com.example.stock.core.domain.hedge.model.HedgeRules
import java.math.BigDecimal
import java.math.RoundingMode

/** 決策紀錄存的文字和數字（2026-12-19，純計算） */
object HedgeDecisionText {

    /** 空單比例的三個數字，例如「25%–35%（目標 30%）」 */
    fun ratioSummary(lowerBandBp: Long, targetBp: Long, upperBandBp: Long): String =
        "${bp(lowerBandBp)}–${bp(upperBandBp)}（目標 ${bp(targetBp)}）"

    fun ratioSummary(rules: HedgeRules): String = ratioSummary(rules.lowerBandBp, rules.targetBp, rules.upperBandBp)

    /** 出金門檻的三個數字，例如「≥ 400% 出金降回 300%，低於 200% 要補」 */
    fun withdrawSummary(floorPct: Long, basePct: Long, triggerPct: Long): String =
        "≥ $triggerPct% 出金降回 $basePct%，低於 $floorPct% 要補"

    fun withdrawSummary(rules: HedgeRules): String =
        withdrawSummary(rules.maintenanceFloorPct, rules.maintenanceBasePct, rules.withdrawTriggerPct)

    /** 原因整理成一行：去頭尾空白、換行改成空格、超過上限截掉 */
    fun normalizeReason(text: String): String =
        text.replace(Regex("\\s*[\\r\\n]+\\s*"), " ").trim().take(HedgeDecisionLog.REASON_MAX_LENGTH)

    /** 維持率（%，例如 316.67）→ ×100 的整數 */
    fun pctTimes100(pct: BigDecimal?): Long? = pct?.movePointRight(2)?.setScale(0, RoundingMode.HALF_UP)?.toLong()

    /** 避險比例（0.19158）→ bp（1916） */
    fun ratioBp(ratio: BigDecimal?): Long? = ratio?.movePointRight(4)?.setScale(0, RoundingMode.HALF_UP)?.toLong()

    /** bp → 「30%」「30.5%」 */
    fun bp(value: Long): String {
        val pct = BigDecimal.valueOf(value).movePointLeft(2).stripTrailingZeros()
        return pct.toPlainString() + "%"
    }

    /** ×100 → 「316.67%」 */
    fun pctTimes100Text(value: Long): String =
        BigDecimal.valueOf(value).movePointLeft(2).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "%"
}
