package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.calc.OptionIndexDistanceCalculator
import com.example.stock.core.domain.hedge.calc.OptionRiskBudgetCalculator
import com.example.stock.core.domain.hedge.calc.OptionSpreadCalculator
import com.example.stock.core.domain.hedge.calc.OptionStrikeSuggestionCalculator
import com.example.stock.core.domain.hedge.calc.OptionTakeProfitCalculator
import com.example.stock.core.domain.hedge.model.OptionEntry
import com.example.stock.core.domain.hedge.model.OptionExpiryKind
import com.example.stock.core.domain.hedge.model.OptionIncomeAllocation
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionRentSplit
import com.example.stock.core.domain.hedge.model.OptionRiskBudget
import com.example.stock.core.domain.hedge.model.OptionSideBudget
import com.example.stock.core.domain.hedge.model.OptionSpendSplit
import com.example.stock.core.domain.hedge.model.OptionSpreadFigures
import com.example.stock.core.domain.hedge.model.OptionSpreadRow
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import com.example.stock.feature.hedge.common.FormulaExplanation
import com.example.stock.feature.hedge.common.FormulaItem
import com.example.stock.feature.hedge.common.HedgeFormat
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/**
 * 選擇權收租各區塊的公式說明（2026-12-15，點標題旁的 i）。
 * 只把既有計算的公式寫成白話，再用你現在的數字代一次；不另外算一套規則。
 */
object OptionFormulaText {

    /** 還沒填試算時，舉例用的寬度與兩腳點數（收到 12 點） */
    private const val EXAMPLE_WIDTH = 50L
    private const val EXAMPLE_SELL_TIMES100 = 3_000L
    private const val EXAMPLE_BUY_TIMES100 = 1_800L

    /** 最大獲利只扣開倉一次的前提；歸零不再收是推論，不能寫成期貨商確認過 */
    private const val ONLY_OPEN_COST =
        "前提是放到結算、兩腳都歸零，所以只算開倉那一次。歸零不再收手續費和稅是照公開資料推的，還沒跟期貨商確認，以對帳單為準。"

    /** 風險預算：Call、Put 各一份 */
    fun budget(budget: OptionRiskBudget, config: OptionRentConfig): FormulaExplanation {
        val distance = HedgeFormat.bp(config.strikeDistanceBp)
        val lossShare = share(config.lossShareBp)
        return FormulaExplanation(
            title = "風險預算怎麼算",
            intro = "風險預算是收租最多願意虧多少。指數動 $distance，撐這邊的部位大約賺「名目 × $distance」，" +
                "只拿其中 $lossShare 去冒險。Call 用長方名目撐（指數漲時長方在賺），Put 用淨空單名目撐（指數跌時空單在賺）。",
            items = sideItems(budget.call, "長方名目", config) + sideItems(budget.put, "淨空單名目", config)
        )
    }

    private fun sideItems(side: OptionSideBudget, notionalLabel: String, config: OptionRentConfig): List<FormulaItem> {
        val label = side.type.label
        val budgetItem = FormulaItem(
            name = "$label 風險預算",
            formula = "$notionalLabel × 履約價距離幅度 ${HedgeFormat.bp(config.strikeDistanceBp)} × 虧損佔比上限 ${share(config.lossShareBp)}",
            mine = "${HedgeFormat.money(side.notional)} × ${HedgeFormat.bp(config.strikeDistanceBp)} × " +
                "${HedgeFormat.bp(config.lossShareBp)} = ${HedgeFormat.money(side.budget)}"
        )
        val usageItem = FormulaItem(
            name = "$label 使用率",
            formula = "未平倉最大虧損 ÷ 風險預算。超過 80% 算接近上限，超過 100% 算超出。",
            mine = side.usage?.let {
                "${HedgeFormat.money(side.openMaxLoss)} ÷ ${HedgeFormat.money(side.budget)} = ${HedgeFormat.percent(it)}"
            } ?: "風險預算是 0，算不出使用率。"
        )
        val remainingItem = FormulaItem(
            name = "$label 剩下的預算",
            formula = "風險預算 − 未平倉最大虧損（這邊還沒平倉的每組最大虧損加起來）。負數代表超出。",
            mine = "${HedgeFormat.money(side.budget)} − ${HedgeFormat.money(side.openMaxLoss)} = ${HedgeFormat.money(side.remaining)}"
        )
        return listOf(budgetItem, usageItem, remainingItem)
    }

    /**
     * 收租組數試算。寬度或兩腳點數還沒填時，用寬度 50、收 12 點舉例。
     *
     * @param entry 填好的兩腳；還沒填好是 null
     * @param kind 選的種類，舉例時用它的手續費
     * @param remaining 選的那一邊剩下的預算
     * @param index 加權指數；沒有時建議點位只寫公式
     */
    fun trial(
        type: OptionSpreadType,
        widthPoints: Long?,
        entry: OptionEntry?,
        kind: OptionExpiryKind,
        remaining: Long,
        config: OptionRentConfig,
        index: BigDecimal?
    ): FormulaExplanation {
        val filled = widthPoints != null && entry != null
        val width = widthPoints ?: EXAMPLE_WIDTH
        val legs = entry ?: OptionEntry(EXAMPLE_SELL_TIMES100, EXAMPLE_BUY_TIMES100, kind, config.feePerLot(kind))
        val premiumText = HedgeFormat.priceInput(legs.netPremiumTimes100)
        val legsText = "賣方 ${HedgeFormat.priceInput(legs.sellPremiumTimes100)} 點、買方 ${HedgeFormat.priceInput(legs.buyPremiumTimes100)} 點"
        val pointValue = config.pointValue
        val perSet = OptionSpreadCalculator.figures(width, legs, 1L, pointValue)
        val threshold = HedgeFormat.priceInput(perSet.earlyCloseThresholdTimes100)
        val sets = OptionRiskBudgetCalculator.setsAvailable(remaining, perSet.maxLoss)
        val multiple = HedgeFormat.priceInput(config.takeProfitMultipleTimes100)
        val setsMine = when {
            sets == null -> "收到點數要小於寬度才算得出來。"
            remaining <= 0L -> "剩下的預算 ${HedgeFormat.money(remaining)}，不夠一組 → 0 組"
            else -> {
                val exact = BigDecimal.valueOf(remaining).divide(BigDecimal.valueOf(perSet.maxLoss), 2, RoundingMode.DOWN)
                "${HedgeFormat.money(remaining)} ÷ ${HedgeFormat.money(perSet.maxLoss)} = ${exact.toPlainString()}，小數捨去 → $sets 組"
            }
        }
        return FormulaExplanation(
            title = "收租組數試算怎麼算",
            intro = if (filled) {
                "台指選擇權每點 ${HedgeFormat.money(pointValue)} 元。下面用你填的寬度 $width 點、${legsText}代入。"
            } else {
                "台指選擇權每點 ${HedgeFormat.money(pointValue)} 元。還沒填寬度和兩腳點數，先用寬度 $width 點、${legsText}舉例。"
            },
            items = listOf(
                receivedItem(legs),
                FormulaItem(
                    name = "提前平倉門檻",
                    formula = "寬度 − 收到點數，也就是每組最多會虧的點數。",
                    mine = "$width − $premiumText = $threshold 點"
                ),
                FormulaItem(
                    name = "每組最大虧損",
                    formula = "（寬度 − 收到點數）× 每點 ${HedgeFormat.money(pointValue)} 元。指數一路衝過買方履約價時虧這麼多，沒加手續費和稅。",
                    mine = "($width − $premiumText) × ${HedgeFormat.money(pointValue)} = ${HedgeFormat.money(perSet.maxLoss)}"
                ),
                *costItems(legs, perSet, 1L, pointValue).toTypedArray(),
                maxProfitItem("每組最大獲利", legs.netPremiumTimes100, perSet, 1L, pointValue),
                FormulaItem(
                    name = "突破時建議取利（每組）",
                    formula = "每組最大虧損 × 取利倍數 $multiple。指數碰到 SC 時賣這麼多現貨取利，先留一份最大虧損當預留金。",
                    mine = "${HedgeFormat.money(perSet.maxLoss)} × $multiple = " +
                        HedgeFormat.money(OptionTakeProfitCalculator.suggested(perSet.maxLoss, config.takeProfitMultipleTimes100))
                ),
                FormulaItem(
                    name = "${type.label} 還能開幾組",
                    formula = "剩下的預算 ÷ 每組最大虧損，小數捨去。剩下的預算 = 風險預算 − 這邊未平倉最大虧損。",
                    mine = setsMine
                ),
                strikeItem(type, index, config, widthPoints)
            )
        )
    }

    private fun receivedItem(entry: OptionEntry): FormulaItem {
        val p = HedgeFormat::priceInput
        return FormulaItem(
            name = "收到點數",
            formula = "賣方點數 − 買方點數",
            mine = "${p(entry.sellPremiumTimes100)} − ${p(entry.buyPremiumTimes100)} = ${p(entry.netPremiumTimes100)} 點"
        )
    }

    /** 開倉的手續費和期交稅；沒有算（舊紀錄）時是空的 */
    private fun costItems(entry: OptionEntry, figures: OptionSpreadFigures, sets: Long, pointValue: Long): List<FormulaItem> {
        val cost = figures.openCost ?: return emptyList()
        val m = HedgeFormat::money
        val p = HedgeFormat::priceInput
        val times = if (sets == 1L) "" else " × $sets 組"
        return listOf(
            FormulaItem(
                name = "手續費",
                formula = "每口手續費 × 2 腳 × 組數。賣方、買方各收一次，${entry.kind.label}每口 ${m(entry.feePerLot)} 元。",
                mine = "${m(entry.feePerLot)} × 2$times = ${m(cost.fee)}"
            ),
            FormulaItem(
                name = "期交稅",
                formula = "每腳是點數 × 每點 ${m(pointValue)} 元 × 0.1%，每口四捨五入到元，再乘組數。",
                mine = "賣方 ${p(entry.sellPremiumTimes100)} × ${m(pointValue)} × 0.1%$times → ${m(cost.sellTax)}；" +
                    "買方 ${p(entry.buyPremiumTimes100)} × ${m(pointValue)} × 0.1%$times → ${m(cost.buyTax)}；合計 ${m(cost.tax)}"
            )
        )
    }

    private fun maxProfitItem(
        name: String,
        premiumTimes100: Long,
        figures: OptionSpreadFigures,
        sets: Long,
        pointValue: Long
    ): FormulaItem {
        val m = HedgeFormat::money
        val gross = "${HedgeFormat.priceInput(premiumTimes100)} × ${m(pointValue)}" + if (sets == 1L) "" else " × $sets"
        val cost = figures.openCost ?: return FormulaItem(
            name = name,
            formula = "收到點數 × 每點 ${m(pointValue)} 元 × 組數。這組以前只記收到點數，沒扣手續費和稅；點那組補填兩腳點數就會扣。",
            mine = "$gross = ${m(figures.maxProfit)}（沒扣手續費和稅）"
        )
        return FormulaItem(
            name = name,
            formula = "收到點數 × 每點 ${m(pointValue)} 元 × 組數 − 手續費 − 期交稅。$ONLY_OPEN_COST",
            mine = "$gross − ${m(cost.fee)} − ${m(cost.tax)} = ${m(figures.maxProfit)}"
        )
    }

    /** 建議 SC／SP 點位的說明 */
    fun strikeItem(type: OptionSpreadType, index: BigDecimal?, config: OptionRentConfig, widthPoints: Long?): FormulaItem {
        val distance = HedgeFormat.bp(config.strikeDistanceBp)
        val interval = config.strikeIntervalPoints
        val names = OptionLegNames.of(type)
        val formula = when (type) {
            OptionSpreadType.CALL ->
                "SC = 加權指數 × (1 + $distance)，往上取到 $interval 點的整數倍；BC = SC ＋ 寬度。往上取，SC 不會比 $distance 更近。"
            OptionSpreadType.PUT ->
                "SP = 加權指數 × (1 − $distance)，往下取到 $interval 點的整數倍；BP = SP − 寬度。往下取，SP 不會比 $distance 更近。"
        }
        val suggestion = index?.let {
            OptionStrikeSuggestionCalculator.suggest(type, it, config.strikeDistanceBp, widthPoints, interval)
        }
        val mine = if (index == null || suggestion == null) {
            "還沒有加權指數，到「持有部位」抓最新指數或手動輸入。"
        } else {
            val sign = if (type == OptionSpreadType.CALL) "+" else "−"
            val factor = BigDecimal.ONE.let {
                val d = BigDecimal.valueOf(config.strikeDistanceBp).movePointLeft(4)
                if (type == OptionSpreadType.CALL) it + d else it - d
            }.stripTrailingZeros().toPlainString()
            "${HedgeFormat.spotPrice(index)} × $factor（1 $sign $distance）= ${point(suggestion.targetPrice)} → ${names.sell} ${suggestion.sellStrike}" +
                (suggestion.buyStrike?.let { "，${names.buy} $it" } ?: "")
        }
        return FormulaItem(name = "建議 ${names.sell} 點位", formula = formula, mine = mine)
    }

    /** 持有部位：每組的門檻、最大虧損／獲利、離 SC／BC 幾點，以及最大虧損合計 */
    fun positions(openRows: List<OptionSpreadRow>, index: BigDecimal?, config: OptionRentConfig): FormulaExplanation {
        val pointValue = HedgeFormat.money(config.pointValue)
        val sample = openRows.firstOrNull()
        val items = mutableListOf<FormulaItem>()
        if (sample == null) {
            items += FormulaItem("提前平倉門檻", "寬度 − 收到點數（點）。寬度 = 賣方和買方履約價差幾點。")
            items += FormulaItem("最大虧損", "（寬度 − 收到點數）× 每點 $pointValue 元 × 組數，沒加手續費和稅。")
            items += FormulaItem("最大獲利", "收到點數 × 每點 $pointValue 元 × 組數 − 手續費 − 期交稅。$ONLY_OPEN_COST")
            items += FormulaItem("最大虧損合計", "每組未平倉的最大虧損加起來。", "目前沒有未平倉的價差。")
        } else {
            val spread = sample.spread
            val figures = sample.figures
            val names = OptionLegNames.of(spread.type)
            val width = abs(spread.sellStrike - spread.buyStrike)
            val premium = HedgeFormat.priceInput(spread.premiumTimes100)
            val head = "${spread.type.label} ${spread.sellStrike}／${spread.buyStrike} × ${spread.sets} 組"
            spread.entry?.let { items += receivedItem(it) }
            items += FormulaItem(
                "提前平倉門檻",
                "寬度 − 收到點數（點）。寬度 = 賣方和買方履約價差幾點。",
                "$head：$width − $premium = ${HedgeFormat.priceInput(figures.earlyCloseThresholdTimes100)} 點"
            )
            items += FormulaItem(
                "最大虧損",
                "（寬度 − 收到點數）× 每點 $pointValue 元 × 組數，沒加手續費和稅。",
                "($width − $premium) × $pointValue × ${spread.sets} = ${HedgeFormat.money(figures.maxLoss)}"
            )
            spread.entry?.let { items += costItems(it, figures, spread.sets, config.pointValue) }
            items += maxProfitItem("最大獲利", spread.premiumTimes100, figures, spread.sets, config.pointValue)
            val losses = openRows.map { it.figures.maxLoss }
            items += FormulaItem(
                "最大虧損合計",
                "每組未平倉的最大虧損加起來。",
                if (losses.size > 1) {
                    losses.joinToString(" ＋ ") { HedgeFormat.money(it) } + " = ${HedgeFormat.money(losses.sum())}"
                } else {
                    HedgeFormat.money(losses.sum())
                }
            )
            val distanceFormula = when (spread.type) {
                OptionSpreadType.CALL -> "離 SC = SC − 指數，離 BC = BC − 指數。變 0 以下就是碰到了：碰到 SC 可以取利，碰到 BC 考慮提前平倉。"
                OptionSpreadType.PUT -> "離 SP = 指數 − SP，離 BP = 指數 − BP。變 0 以下就是碰到了，碰到 BP 考慮提前平倉。"
            }
            val distanceMine = index?.let {
                val distance = OptionIndexDistanceCalculator.of(spread, it)
                val idx = HedgeFormat.spotPrice(it)
                when (spread.type) {
                    OptionSpreadType.CALL ->
                        "${spread.sellStrike} − $idx ≈ ${distance.toSell} 點；${spread.buyStrike} − $idx ≈ ${distance.toBuy} 點"
                    OptionSpreadType.PUT ->
                        "$idx − ${spread.sellStrike} ≈ ${distance.toSell} 點；$idx − ${spread.buyStrike} ≈ ${distance.toBuy} 點"
                }
            } ?: "還沒有加權指數，抓到或手動輸入後才算得出來。"
            items += FormulaItem("離 ${names.sell}／${names.buy} 幾點", distanceFormula, distanceMine)
        }
        return FormulaExplanation(
            title = "持有部位怎麼算",
            intro = if (sample != null && openRows.size > 1) "下面用第一組代入，其他組算法一樣。" else null,
            items = items
        )
    }

    /**
     * 資金分配：取利、退回的預留金、租金各自怎麼分。每筆照記錄當時的比例（2026-12-23），
     * 用過幾種比例就代入幾次；config 是現在的設定，只給之後記錄的用。
     */
    fun allocation(allocation: OptionIncomeAllocation, config: OptionRentConfig): FormulaExplanation {
        val a = allocation
        val m = HedgeFormat::money
        val takeProfitReserved = a.takeProfitTotal - a.takeProfitAvailable
        val spendNow = share(config.takeProfitSpendBp)
        return FormulaExplanation(
            title = "資金分配怎麼算",
            intro = "收租有三筆錢：指數碰到 SC 時賣現貨的取利、平倉後退回的預留金、沒被突破的租金。" +
                "每筆照記錄當時的比例分，之後改設定不會重算以前的。",
            items = listOf(
                FormulaItem(
                    "預留金（未平倉）",
                    "每組取利時先留 min(取利, 這組最大虧損)，萬一虧滿就用它付。這裡是還沒平倉那些組的合計。",
                    m(a.reserved)
                ),
                FormulaItem(
                    "取利可用",
                    "取利實收 − 每組留下的預留金",
                    "${m(a.takeProfitTotal)} − ${m(takeProfitReserved)} = ${m(a.takeProfitAvailable)}"
                ),
                FormulaItem(
                    "取利的可花／滾回池子",
                    "可花 = 取利可用 × 記錄取利當時的可花比例；剩下的滾回備用金池。現在設定 $spendNow，之後記的取利用這個。",
                    spendLines(a.takeProfitSplits)
                ),
                FormulaItem(
                    "退回的預留金",
                    "平倉後沒用到的預留金也是取利來的錢：可花 = 退回的 × 平倉當時的取利可花比例；剩下的滾回備用金池。",
                    spendLines(a.reserveSplits)
                ),
                FormulaItem(
                    "租金",
                    "每組平倉後沒被突破的結算損益加起來。被突破的虧損先用預留金付，不夠的算「超過預留金的虧損」。",
                    if (a.legacyReserveInRent > 0L) {
                        "${m(a.rentTotal)}，其中 ${m(a.legacyReserveInRent)} 是改版前平倉退回的預留金，照舊規則和租金一起分。"
                    } else {
                        m(a.rentTotal)
                    }
                ),
                FormulaItem(
                    "租金的留存／滾回池子／可花",
                    "照平倉當時的比例：留存、買回各乘自己的比例，可花 = 剩下的；買回那份滾回備用金池。" +
                        "現在設定留存 ${share(config.rentKeepBp)}、買回 ${share(config.rentBuyBackBp)}，之後平倉的用這個。",
                    rentLines(a.rentSplits)
                ),
                FormulaItem(
                    "虧損準備餘額",
                    "留存 − 超過預留金的虧損 − 已歸零。負數代表留存不夠，差額從現貨取利補。" +
                        "歸零只清掉帳面數字，可花、備用金池和期貨帳戶都不變。",
                    "${m(a.rentKeep)} − ${m(a.lossBeyondReserve)} − ${m(a.lossReserveCleared)} = ${m(a.lossReserveBalance)}"
                ),
                FormulaItem(
                    "可花欠額",
                    "可花應得（取利 ＋ 退回的預留金 ＋ 租金）− 已花 − 已撥捐款",
                    "(${m(a.takeProfitSpend)} ＋ ${m(a.reserveSpend)} ＋ ${m(a.rentSpend)}) − ${m(a.spent)} − ${m(a.donatedTotal)} = ${m(a.spendOwed)}"
                ),
                FormulaItem(
                    "滾回備用金池",
                    "分給買回的累計：取利 ＋ 退回的預留金 ＋ 租金。不是池子現在的餘額，也不用另外記；" +
                        "能買回多少看期貨分頁「備用金池」的可買回。",
                    "${m(a.takeProfitBuyBack)} ＋ ${m(a.reserveBuyBack)} ＋ ${m(a.rentBuyBack)} = ${m(a.buyBackShare)}"
                )
            )
        )
    }

    /** 每種比例一行；用過兩種以上時最後加一行合計 */
    private fun spendLines(splits: List<OptionSpendSplit>): String {
        val m = HedgeFormat::money
        val lines = splits.map {
            "${m(it.amount)} × ${HedgeFormat.bp(it.spendBp)} = ${m(it.spend)}；${m(it.amount)} − ${m(it.spend)} = ${m(it.buyBack)}"
        }
        val total = "合計可花 ${m(splits.sumOf { it.spend })}、滾回池子 ${m(splits.sumOf { it.buyBack })}"
        return withTotal(lines, total)
    }

    private fun rentLines(splits: List<OptionRentSplit>): String {
        val m = HedgeFormat::money
        val lines = splits.map {
            "${m(it.amount)} × ${HedgeFormat.bp(it.keepBp)} = ${m(it.keep)}；" +
                "${m(it.amount)} × ${HedgeFormat.bp(it.buyBackBp)} = ${m(it.buyBack)}；" +
                "${m(it.amount)} − ${m(it.keep)} − ${m(it.buyBack)} = ${m(it.spend)}"
        }
        val total = "合計留存 ${m(splits.sumOf { it.keep })}、滾回池子 ${m(splits.sumOf { it.buyBack })}、可花 ${m(splits.sumOf { it.spend })}"
        return withTotal(lines, total)
    }

    private fun withTotal(lines: List<String>, total: String): String = when (lines.size) {
        0 -> "目前沒有。"
        1 -> lines.single()
        else -> (lines + total).joinToString("\n")
    }

    /** 比例的白話：3333 → 約 1/3（33.33%） */
    private fun share(bp: Long): String = when (bp) {
        3333L -> "約 1/3（33.33%）"
        5000L -> "一半（50%）"
        else -> HedgeFormat.bp(bp)
    }

    /** 點位保留兩位小數、去掉多的 0 */
    private fun point(value: BigDecimal): String =
        HedgeFormat.spotPrice(value.setScale(2, RoundingMode.HALF_UP))
}
