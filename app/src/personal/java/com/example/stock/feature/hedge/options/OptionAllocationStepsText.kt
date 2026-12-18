package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.model.OptionIncomeAllocation
import com.example.stock.feature.hedge.common.HedgeFormat

/**
 * 資金分配頁「怎麼算的」（2026-12-18 精簡）：最上面只放可花、買回兩個欠額，
 * 原本列在畫面上的取利、結算回收、應得／已花等數字改成一步一步的白話，點開才看到。
 * 只是把同一份 OptionIncomeAllocation 換個說法，不重算任何東西。
 */
object OptionAllocationStepsText {

    data class Steps(val steps: List<String>, val notes: List<String>)

    fun of(allocation: OptionIncomeAllocation, cumulativeNetRent: Long): Steps {
        val a = allocation
        val m = HedgeFormat::money
        val takeProfitReserved = a.takeProfitTotal - a.takeProfitAvailable
        val steps = listOf(
            "取利（突破後賣現貨）：實收合計 ${m(a.takeProfitTotal)}。每組先留下這組的最大虧損當預留金" +
                "（共 ${m(takeProfitReserved)}，其中還沒平倉的組現在留著 ${m(a.reserved)}），" +
                "剩下 ${m(a.takeProfitAvailable)} 可以用，照比例分成可花 ${m(a.takeProfitSpend)}、買回 ${m(a.takeProfitBuyBack)}。",
            "結算回收（平倉後）：每組拿回預留金加上結算損益，沒被突破的話預留金和租金都回來，虧滿就由預留金付。" +
                "拿回來的合計 ${m(a.settlementReturn)}，照比例分成留存 ${m(a.rentKeep)}、買回 ${m(a.rentBuyBack)}、可花 ${m(a.rentSpend)}。" +
                "已平倉的累計淨收租是 ${HedgeFormat.signedMoney(cumulativeNetRent)}。",
            lossStep(a),
            "可花：應得 ${m(a.takeProfitSpend)} ＋ ${m(a.rentSpend)} = ${m(a.spendShare)}，" +
                "減掉已花 ${m(a.spent)}、已撥捐款 ${m(a.donatedTotal)}，" + owedText(a.spendOwed, overLabel = "多花了"),
            "買回現貨：應得 ${m(a.takeProfitBuyBack)} ＋ ${m(a.rentBuyBack)} = ${m(a.buyBackShare)}，" +
                "減掉已記 ${m(a.boughtBack)}，" + owedText(a.buyBackOwed, overLabel = "多記了")
        )
        return Steps(steps = steps, notes = NOTES)
    }

    private fun lossStep(a: OptionIncomeAllocation): String {
        val m = HedgeFormat::money
        return when {
            a.lossBeyondReserve == 0L ->
                "留存是下次虧損的準備：目前沒有哪組虧得比預留金多，虧損準備餘額就是留存 ${HedgeFormat.signedMoney(a.lossReserveBalance)}。"
            a.lossReserveBalance < 0L ->
                "有的組虧得比預留金多，多出的 ${m(a.lossBeyondReserve)} 從留存扣，留存不夠，" +
                    "虧損準備餘額 ${HedgeFormat.signedMoney(a.lossReserveBalance)}，差的要從現貨取利補。"
            else ->
                "有的組虧得比預留金多，多出的 ${m(a.lossBeyondReserve)} 從留存扣，" +
                    "留存剩 ${HedgeFormat.signedMoney(a.lossReserveBalance)}，就是虧損準備餘額。"
        }
    }

    private fun owedText(owed: Long, overLabel: String): String =
        if (owed >= 0L) "還要拿出來 ${HedgeFormat.money(owed)}（欠額）。" else "$overLabel ${HedgeFormat.money(-owed)}（欠額是負的）。"

    private val NOTES = listOf(
        "記錄買回會記一筆期貨出金，錢進你選的現金帳戶；買股票自己到交易紀錄照平常記。",
        "可花不進空單取利的獎勵帳戶，另外記；從期貨帳戶出金時不要勾「空單取利出金」。",
        "撥捐款從可花的錢裡出，在「捐款」那張卡記。"
    )
}
