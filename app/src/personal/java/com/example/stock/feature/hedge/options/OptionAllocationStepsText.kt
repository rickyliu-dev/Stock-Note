package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.model.OptionIncomeAllocation
import com.example.stock.feature.hedge.common.HedgeFormat

/**
 * 資金分配頁「怎麼算的」（2026-12-18 精簡）：最上面只放可花欠額，
 * 原本列在畫面上的取利、退回的預留金、租金、應得／已花等數字改成一步一步的白話，點開才看到。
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
                "剩下 ${m(a.takeProfitAvailable)} 可以用，照記錄取利當時的比例分成可花 ${m(a.takeProfitSpend)}、滾回備用金池 ${m(a.takeProfitBuyBack)}。",
            "平倉後：沒用到的預留金退回 ${m(a.reserveReturn)}，照平倉當時的取利比例分成可花 ${m(a.reserveSpend)}、滾回備用金池 ${m(a.reserveBuyBack)}；" +
                "租金 ${m(a.rentTotal)}${legacyNote(a)}分成留存 ${m(a.rentKeep)}、滾回備用金池 ${m(a.rentBuyBack)}、可花 ${m(a.rentSpend)}。" +
                "虧損由預留金付。已平倉的累計淨收租是 ${HedgeFormat.signedMoney(cumulativeNetRent)}。",
            lossStep(a),
            "可花：應得 ${m(a.takeProfitSpend)} ＋ ${m(a.reserveSpend)} ＋ ${m(a.rentSpend)} = ${m(a.spendShare)}，" +
                "減掉已花 ${m(a.spent)}、已撥捐款 ${m(a.donatedTotal)}，" + owedText(a.spendOwed),
            poolStep(a)
        )
        return Steps(steps = steps, notes = NOTES)
    }

    /** v36 以前平倉的組照舊規則，退回的預留金算在租金裡一起分三份 */
    private fun legacyNote(a: OptionIncomeAllocation): String =
        if (a.legacyReserveInRent > 0L) "（含改版前平倉退回的預留金 ${HedgeFormat.money(a.legacyReserveInRent)}，照舊規則一起分）" else ""

    private fun lossStep(a: OptionIncomeAllocation): String {
        val m = HedgeFormat::money
        return when {
            a.lossReserveCleared > 0L ->
                "留存 ${m(a.rentKeep)}，減掉超過預留金的虧損 ${m(a.lossBeyondReserve)}、已歸零 ${m(a.lossReserveCleared)}，" +
                    "虧損準備餘額 ${HedgeFormat.signedMoney(a.lossReserveBalance)}" +
                    (if (a.lossReserveBalance < 0L) "，差的要從現貨取利補。" else "。") +
                    "歸零只清掉帳面數字，可花、備用金池和期貨帳戶都不變。"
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

    /** 滾回備用金池的錢（2026-12-30）：三個來源加起來，減掉改版前已經買回的 */
    private fun poolStep(a: OptionIncomeAllocation): String {
        val m = HedgeFormat::money
        val share = "滾回備用金池：取利 ${m(a.takeProfitBuyBack)} ＋ 退回的預留金 ${m(a.reserveBuyBack)} ＋ 租金 ${m(a.rentBuyBack)}" +
            " = ${m(a.buyBackShare)}"
        return when {
            a.boughtBack == 0L -> "$share。"
            a.rolledIntoPool >= 0L -> "$share，減掉以前已買回的 ${m(a.boughtBack)}，滾回池子的是 ${m(a.rolledIntoPool)}。"
            else -> "$share，以前已買回 ${m(a.boughtBack)}，比分到的多 ${m(-a.rolledIntoPool)}，所以沒有滾回池子。"
        }
    }

    private fun owedText(owed: Long): String =
        if (owed >= 0L) "還要拿出來 ${HedgeFormat.money(owed)}（欠額）。" else "多花了 ${HedgeFormat.money(-owed)}（欠額是負的）。"

    private val NOTES = listOf(
        "每筆照記錄當時的比例分，在設定改比例只影響之後記錄的取利和平倉。",
        "滾回池子的錢不用另外記。能買回多少，看期貨分頁「備用金池」的可買回；買了照平常記交易就好。",
        "可花不進空單取利的獎勵帳戶，另外記；從期貨帳戶出金時不要勾「空單取利出金」。",
        "撥捐款從可花的錢裡出，在「捐款」那張卡記。"
    )
}
