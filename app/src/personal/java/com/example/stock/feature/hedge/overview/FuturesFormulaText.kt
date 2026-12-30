package com.example.stock.feature.hedge.overview

import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.MaintenanceAction
import com.example.stock.core.domain.hedge.model.ReservePool
import com.example.stock.feature.hedge.common.FormulaExplanation
import com.example.stock.feature.hedge.common.FormulaItem
import com.example.stock.feature.hedge.common.HedgeFormat
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 期貨分頁各區塊的公式說明（2026-12-15，點標題旁的 i）。
 * 只把既有計算的公式寫成白話，再用你現在的數字代一次；結果取既有計算的值，不另外算一套。
 */
object FuturesFormulaText {

    /** 維持率、狀態、可出金或要補的金額 */
    fun maintenance(overview: HedgeOverview): FormulaExplanation {
        val rules = overview.rules
        val record = overview.latestMargin
        val ratio = overview.maintenance?.ratioPct
        val equity = overview.marginEquity
        val margin = record?.originalMarginTotal
        val none = "還沒輸入維持率，輸入一次就會帶你的數字。"
        val base = "${rules.maintenanceBasePct}%"
        val action = overview.maintenanceAction
        val actionMine = when {
            equity == null || margin == null -> none
            action is MaintenanceAction.Withdraw ->
                "可出金 = ${HedgeFormat.money(equity)} − ${HedgeFormat.money(margin)} × $base = ${HedgeFormat.money(action.amount)}"
            action is MaintenanceAction.TopUp ->
                "要補 = ${HedgeFormat.money(margin)} × $base − ${HedgeFormat.money(equity)} = ${HedgeFormat.money(action.required)}"
            else -> "在 ${rules.maintenanceFloorPct}% 和 ${rules.withdrawTriggerPct}% 之間，不用動。"
        }
        return FormulaExplanation(
            title = "維持率怎麼算",
            intro = "維持率看期貨帳戶的錢夠不夠撐住部位。每週抄一次期貨商的權益總值（權益數＋未沖銷選擇權市值）和原始保證金合計。" +
                "權益總值已經扣掉賣出價差現在買回要花的錢，拿來算可出金比較不會多拿。",
            items = listOf(
                FormulaItem(
                    "權益總值",
                    "最後一次輸入的權益總值 + 輸入後的入金 − 輸入後的出金。記錄、修改、刪除期貨出入金都會直接跟著變；" +
                        "日期比輸入日期早的當作已經在你填的數字裡，不再加減。",
                    if (record != null && equity != null) {
                        "${HedgeFormat.money(record.equity)} ${term(overview.marginTransferChange)} = ${HedgeFormat.money(equity)}"
                    } else {
                        none
                    }
                ),
                FormulaItem(
                    "維持率",
                    "權益總值 ÷ 原始保證金合計 × 100%",
                    if (equity != null && margin != null && ratio != null) {
                        "${HedgeFormat.money(equity)} ÷ ${HedgeFormat.money(margin)} × 100% = ${pct(ratio)}"
                    } else {
                        none
                    }
                ),
                FormulaItem(
                    "估算維持率（參考）",
                    "估算權益總值 = 上面的權益總值 + 輸入後的期貨損益變化；再除以目前部位的原始保證金合計。" +
                        "損益用 App 的現價算，未平倉的收租不算，手續費平倉才扣，所以只當參考；可出金和動作還是用上面的權益總值。" +
                        "輸入時還開著的收租價差已經在你填的數字裡，之後平倉不再加它的損益，下次輸入新數字時校正。",
                    overview.maintenanceEstimate?.let { e ->
                        "${HedgeFormat.money(equity ?: 0L)} ${term(e.pnlChange)}" +
                            " = ${HedgeFormat.money(e.equity)}；÷ ${HedgeFormat.money(e.originalMarginTotal)} × 100% = " +
                            (e.maintenance.ratioPct?.let { pct(it) } ?: "—")
                    } ?: "下次輸入本週維持率後才開始估算。"
                ),
                FormulaItem(
                    "狀態",
                    "${rules.withdrawTriggerPct}% 以上可以出金，降回基準 $base；低於 ${rules.maintenanceFloorPct}% 要補回 $base；中間不動。",
                    ratio?.let { "現在 ${pct(it)}" } ?: none
                ),
                FormulaItem(
                    "可出金／要補的金額",
                    "可出金 = 權益總值 − 原始保證金合計 × $base；要補 = 原始保證金合計 × $base − 權益總值。要補時先用現金帳戶，不夠才賣 ${rules.sellSymbol}。",
                    actionMine
                )
            )
        )
    }

    /** 避險比例：避險基礎、淨空單名目、比例、區間 */
    fun ratio(overview: HedgeOverview): FormulaExplanation {
        val rules = overview.rules
        val notional = overview.notional
        val ratio = overview.ratio.ratio
        return FormulaExplanation(
            title = "避險比例怎麼算",
            intro = "避險比例看空單蓋住多少現貨。比例太低保護不夠，太高漲的時候空單虧太多。",
            items = listOf(
                FormulaItem(
                    "避險基礎",
                    "每檔勾選避險的標的：股數 × 現價 × 權重，再加起來。權重是那檔漲跌和加權指數的倍數，例如正 2 算 2 倍。",
                    HedgeFormat.money(overview.baseValue)
                ),
                FormulaItem(
                    "淨空單名目",
                    "每筆期貨名目 = 現價 × 每點金額 × 口數。淨空單名目 = 空單名目合計 − 多單名目合計。",
                    "${HedgeFormat.money(notional.grossShort)} − ${HedgeFormat.money(notional.grossLong)} = ${HedgeFormat.money(notional.net)}"
                ),
                FormulaItem(
                    "比例",
                    "淨空單名目 ÷ 避險基礎",
                    ratio?.let {
                        "${HedgeFormat.money(notional.net)} ÷ ${HedgeFormat.money(overview.baseValue)} = ${HedgeFormat.percent(it)}"
                    } ?: "避險基礎是 0，算不出比例。"
                ),
                FormulaItem(
                    "區間",
                    "${HedgeFormat.bp(rules.lowerBandBp)} 到 ${HedgeFormat.bp(rules.upperBandBp)} 算正常，目標 ${HedgeFormat.bp(rules.targetBp)}。" +
                        "超出區間時，到檢查點再調口數，平常不動。"
                )
            )
        )
    }

    /** 檢查點：市值變動與結算週 */
    fun checkpoint(overview: HedgeOverview): FormulaExplanation {
        val rules = overview.rules
        val last = overview.latestRebalance
        val change = overview.checkpoint.baseChange
        val trigger = HedgeFormat.bp(rules.rebalanceTriggerBp)
        return FormulaExplanation(
            title = "檢查點怎麼算",
            intro = "檢查點是「該不該調整口數」的時間點，兩個條件任一個成立就到了。",
            items = listOf(
                FormulaItem(
                    "加權市值較上次再平衡",
                    "（現在的避險基礎 − 上次再平衡時的避險基礎）÷ 上次再平衡時的避險基礎。漲或跌到 $trigger 就到檢查點。",
                    if (last != null && change != null) {
                        "(${HedgeFormat.money(overview.baseValue)} − ${HedgeFormat.money(last.weightedBaseValue)}) ÷ " +
                            "${HedgeFormat.money(last.weightedBaseValue)} = ${HedgeFormat.signedPercent(change)}"
                    } else {
                        "還沒記錄過再平衡，先記一次建立基準。"
                    }
                ),
                FormulaItem(
                    "結算週",
                    "最近到期的期貨結算日那一週，從週一到結算日當天，也算到檢查點；這週記錄過再平衡就不再提醒。結算日是每月第三個週三（預估，不處理假日順延）。",
                    overview.checkpoint.nextSettlementDate?.let { date ->
                        "下次結算日 $date" + (overview.checkpoint.daysToSettlement?.let { "，剩 $it 天" } ?: "")
                    } ?: "沒有未平倉的契約。"
                )
            )
        )
    }

    /** 備用金池：總池、目標 T、達成率、差額 */
    fun reservePool(pool: ReservePool, rules: HedgeRules): FormulaExplanation {
        val target = HedgeFormat.bp(rules.reserveTargetBp)
        return FormulaExplanation(
            title = "備用金池怎麼算",
            intro = "備用金池是空單虧損時能拿來補的錢，目標是避險基礎的一部分。",
            items = listOf(
                FormulaItem(
                    "總池",
                    "現金合計 ＋ 期貨權益（空單取利的獎勵帳戶不算）",
                    "${HedgeFormat.money(pool.cashTotal)} ＋ ${HedgeFormat.money(pool.equity)} = ${HedgeFormat.money(pool.pool)}"
                ),
                FormulaItem(
                    "目標 T",
                    "避險基礎 × $target",
                    "${HedgeFormat.money(pool.baseValue)} × $target = ${HedgeFormat.money(pool.reserveTarget)}"
                ),
                FormulaItem(
                    "達成率",
                    "總池 ÷ 目標 T",
                    pool.achievementRate?.let {
                        "${HedgeFormat.money(pool.pool)} ÷ ${HedgeFormat.money(pool.reserveTarget)} = ${HedgeFormat.percent(it, decimals = 2)}"
                    } ?: "目標是 0（沒有勾選避險標的），算不出達成率。"
                ),
                FormulaItem(
                    "差額",
                    "總池 − 目標 T。正的是溢出的錢；負的是還差多少，先補池子。",
                    "${HedgeFormat.money(pool.pool)} − ${HedgeFormat.money(pool.reserveTarget)} = ${HedgeFormat.money(pool.difference)}"
                ),
                FormulaItem(
                    "可買回",
                    "差額 − 還沒花的可花，最少 0。捐款從可花出，已經算在裡面；空單取利的獎勵不在池子裡，所以都不用再扣。" +
                        "期貨權益用你最後一次輸入的，大跌時先輸入本週維持率，這個數字才會準。",
                    if (pool.difference > 0L) {
                        "${HedgeFormat.money(pool.difference)} − ${HedgeFormat.money(pool.claims.unspent)}" +
                            (if (pool.difference < pool.claims.unspent) "，不夠扣 → " else " = ") + HedgeFormat.money(pool.buyable)
                    } else {
                        "還沒溢出 → 0"
                    }
                )
            )
        )
    }

    /** 公式裡的加減項：+ 3,000／− 5,000 */
    private fun term(value: Long): String =
        if (value < 0L) "− ${HedgeFormat.money(-value)}" else "+ ${HedgeFormat.money(value)}"

    private fun pct(value: BigDecimal): String =
        value.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "%"
}
