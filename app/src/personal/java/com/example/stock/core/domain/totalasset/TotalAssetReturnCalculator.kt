package com.example.stock.core.domain.totalasset

import com.example.stock.core.domain.hedge.model.FuturesCashTransfer
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import kotlinx.datetime.LocalDate

/**
 * 扣掉出入金後的區間變化（2026-12-18）。
 *
 * @param gain 扣掉出入金後真正賺賠的錢 = 期間變化 − 出入金（淨值模式再把借錢、還款也扣掉）
 * @param flows 期間記到的出入金合計（放進來 +、拿出去 −）
 * @param removed 期間刪掉的其他資產金額（2026-12-24）；只是不再算，已經加回 gain
 * @param debtChange 淨值模式時期間負債的變化（借錢 +、還款 −），當成出入金處理；資產模式是 0
 * @param percent 時間加權報酬 %：每段之間扣掉出入金算漲跌，再一段段連乘；一段都算不出來時 null
 */
data class TotalAssetFlowAdjustedChange(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val gain: Long,
    val flows: Long,
    val debtChange: Long,
    val percent: Double?,
    val removed: Long = 0L
)

/**
 * @param percents 和 points 一一對應的累積報酬 %（第一天 0%）；算不出來的那段沿用前一天
 * @param change 區間變化；points 少於兩個時 null
 */
data class TotalAssetFlowAdjusted(
    val percents: List<Double>,
    val change: TotalAssetFlowAdjustedChange?
)

/**
 * 「扣掉出入金」的純計算（2026-12-18）。
 *
 * 做法（時間加權報酬，和首頁累積損益模式同一種想法）：
 * 相鄰兩天之間，先把這段的出入金從漲跌扣掉，剩下的才是賺賠；
 * 這段的報酬 = 賺賠 ÷（前一天的值 ＋ 出入金的一半），一半是假設錢在這段中間進來。
 * 最後把每一段的 (1 + 報酬) 連乘再減 1。這樣轉薪水進來不會變成上漲，報酬也不會被本金變大稀釋。
 *
 * 手動補的點（2026-12-22）：前後兩段都不扣出入金，資產模式看帳面變化、淨值模式看淨值變化
 * （借錢不改淨值，所以淨值模式那段也不用扣借款、還款）。
 *
 * 刪掉其他資產（2026-12-24）：少掉的金額不是虧損，每一段都加回來，碰到手動點的那段也一樣
 * （手動點的總數是填的時候的全部資產，刪除日以後的就沒有那一項了）。
 *
 * 淨值模式：借錢、還款造成的負債變化也當成出入金（用質押借錢放進帳戶，資產變多、負債也變多，不算賺；
 * 從外面拿錢還貸款，負債變少，也不算賺）。所以淨值模式扣掉出入金後賺賠的錢和資產模式一樣，
 * 只是報酬 % 用淨值當分母，看的是自己的錢的報酬。
 */
object TotalAssetReturnCalculator {

    /**
     * 算進整體資產的出入金：選的帳戶的出入金，加上期貨出入金（期貨一律算在整體資產裡）和其他資產從 0 變有、變 0 的金額。
     * 期貨入金（從現金帳戶出金）記 +、期貨出金記 −；另一邊的現金帳戶有選時那筆會抵掉。
     */
    fun selectFlows(
        accountFlows: List<TotalAssetFlow>,
        futuresTransfers: List<FuturesCashTransfer>,
        accountIds: Set<Long>,
        otherAssets: List<OtherAsset> = emptyList()
    ): List<TotalAssetFlow> {
        val accounts = accountFlows.filter { it.accountId != null && it.accountId in accountIds }
        val futures = futuresTransfers.map {
            TotalAssetFlow(
                date = it.date,
                amount = if (it.direction == FuturesCashTransferDirection.DEPOSIT) it.amount else -it.amount,
                kind = TotalAssetFlowKind.FUTURES
            )
        }
        return (accounts + futures + OtherAssetCalculator.flows(otherAssets)).sortedBy { it.date }
    }

    /**
     * @param points 區間內的紀錄，由舊到新；淨值模式要先用 fillMissingDebt 補好負債
     * @param flows [selectFlows] 的結果；只用日期在 (第一天, 最後一天] 之間的
     * @param removals 刪掉的其他資產（[OtherAssetCalculator.removals]）
     */
    fun adjust(
        points: List<TotalAssetSnapshot>,
        flows: List<TotalAssetFlow>,
        value: TotalAssetChartValue = TotalAssetChartValue.ASSET,
        removals: List<OtherAssetRemoval> = emptyList()
    ): TotalAssetFlowAdjusted {
        if (points.isEmpty()) return TotalAssetFlowAdjusted(emptyList(), null)
        var growth = 1.0
        var periods = 0
        var gainSum = 0L
        var flowSum = 0L
        var removedSum = 0L
        val percents = mutableListOf(0.0)
        points.zipWithNext { previous, current ->
            // 2026-12-22：碰到手動補的點的那段不扣出入金：手動點是自己填的總數，
            // 那段時間 App 裡的出入金（例如剛開始用時「調整」把現金從 0 改成實際餘額）不一定對得上
            val touchesManual = previous.manual || current.manual
            val periodFlows = if (touchesManual) {
                0L
            } else {
                flows.filter { it.date > previous.date && it.date <= current.date }.sumOf { it.amount }
            }
            // 淨值模式：負債多了（借錢）等於拿出去，負債少了（還款）等於放進來。
            // 這要搭配借來的錢記成入金才抵得掉；手動那段沒有出入金，借錢本來就不改淨值，所以也不扣
            val effectiveFlows = if (touchesManual) 0L else periodFlows - debtIncrease(previous, current, value)
            // 刪掉的其他資產在前一天的值裡本來就有，所以只加回賺賠，不動分母
            val removed = OtherAssetCalculator.removedBetween(removals, previous.date, current.date)
            val gain = value.of(current) - value.of(previous) - effectiveFlows + removed
            val base = value.of(previous) + effectiveFlows / 2.0
            if (base > 0.0) {
                growth *= 1.0 + gain / base
                periods++
            }
            gainSum += gain
            flowSum += periodFlows
            removedSum += removed
            percents += (growth - 1.0) * 100.0
        }
        val change = if (points.size < 2) null else TotalAssetFlowAdjustedChange(
            startDate = points.first().date,
            endDate = points.last().date,
            gain = gainSum,
            flows = flowSum,
            debtChange = debtIncrease(points.first(), points.last(), value),
            percent = if (periods > 0) (growth - 1.0) * 100.0 else null,
            removed = removedSum
        )
        return TotalAssetFlowAdjusted(percents, change)
    }

    /** 淨值模式：負債增加多少（借錢 +、還款 −）；資產模式不看負債，回傳 0 */
    private fun debtIncrease(previous: TotalAssetSnapshot, current: TotalAssetSnapshot, value: TotalAssetChartValue): Long =
        when (value) {
            TotalAssetChartValue.ASSET -> 0L
            TotalAssetChartValue.NET -> (current.debt ?: 0L) - (previous.debt ?: 0L)
        }
}
