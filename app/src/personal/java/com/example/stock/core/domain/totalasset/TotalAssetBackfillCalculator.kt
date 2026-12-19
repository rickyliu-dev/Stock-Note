package com.example.stock.core.domain.totalasset

import com.example.stock.core.domain.debt.DebtCalculator
import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.hedge.calc.FuturesPnlCalculator
import com.example.stock.core.domain.hedge.model.FuturesCashTransfer
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.model.AssetSnapshot
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.datetime.LocalDate

/**
 * 整體資產往前推估（2026-12-19，他選的做法，純計算）。真的每天存下來的點不動，只補第一筆真實紀錄以前的日子。
 *
 * - 股票＋現金：選的帳戶首頁資產走勢的每日紀錄（多帳戶走勢那份），股票 = 總資產 − 現金
 * - 負債：用質押、貸款紀錄推回那天的剩餘
 * - 期貨權益：從第一筆真實紀錄 A 的權益數往回扣
 *     權益(D) = 權益(A) − [累計損益(A) − 累計損益(D)] − [淨入金(A) − 淨入金(D)]
 *   累計損益(t) = 期貨部位損益＋已平倉選擇權的已實現損益（t 當天以前平倉的才算）。
 *   t 當天已經平倉的部位用實際已實現損益；還開著的部位沒有那天的期貨價格，用 0050 收盤換算：
 *     那天價格 ≈ 進場價 × 0050(t) ÷ 0050(進場日)
 *   小型 0050 期貨幾乎跟 0050 一樣；小台、微台跟大盤，用 0050 的漲跌比例代替，比較粗。
 *   那天還開著的選擇權不算浮動損益。
 * - 最早一筆期貨部位或出入金之前不畫（那時候的期貨權益不知道）
 */
object TotalAssetBackfillCalculator {

    /** 沒有自己現貨代號（proxySymbol）的指數期貨，用這檔的漲跌比例代替 */
    const val INDEX_PROXY_SYMBOL = "0050"

    /** 推估的第一天：最早一筆期貨部位進場日或出入金日；都沒有時 null（期貨一直是同一個權益數） */
    fun futuresStartDate(positions: List<FuturesPosition>, transfers: List<FuturesCashTransfer>): LocalDate? =
        (positions.map { it.openDate } + transfers.map { it.date }).minOrNull()

    /** 某契約用哪一檔現貨的收盤換算 */
    fun proxySymbol(spec: FuturesContractSpec): String = spec.proxySymbol ?: INDEX_PROXY_SYMBOL

    /**
     * 要查收盤的（代號, 日期）：推估日期 ∪ 第一筆真實紀錄那天，以及每筆部位的進場日。
     */
    fun closesNeeded(
        dates: List<LocalDate>,
        anchorDate: LocalDate,
        positions: List<FuturesPosition>,
        specs: List<FuturesContractSpec>
    ): Set<Pair<String, LocalDate>> {
        val specByCode = specs.associateBy { it.code }
        val days = dates + anchorDate
        return positions.flatMap { position ->
            val spec = specByCode[position.contractCode] ?: return@flatMap emptyList()
            val symbol = proxySymbol(spec)
            val openUntil = position.closeDate
            // 只有部位「開著」的那些日子要價格
            val openDays = days.filter { it >= position.openDate && (openUntil == null || it < openUntil) }
            if (openDays.isEmpty()) emptyList() else (openDays + position.openDate).map { symbol to it }
        }.toSet()
    }

    /**
     * 推估點。
     *
     * @param anchor 第一筆真實紀錄（最早那天）
     * @param trend 選的帳戶首頁資產走勢加總（由舊到新）
     * @param closeOf 收盤價查詢（代號, 日期）→ 價格；沒有時 null，那天就不畫
     * @return 由舊到新；estimated = true
     */
    fun estimate(
        anchor: TotalAssetSnapshot,
        trend: List<AssetSnapshot>,
        positions: List<FuturesPosition>,
        specs: List<FuturesContractSpec>,
        spreads: List<OptionSpread>,
        transfers: List<FuturesCashTransfer>,
        debts: List<DebtRecord>,
        closeOf: (String, LocalDate) -> BigDecimal?
    ): List<TotalAssetSnapshot> {
        val start = futuresStartDate(positions, transfers)
        val anchorCum = cumulativePnl(anchor.date, positions, specs, spreads, closeOf) ?: return emptyList()
        val anchorNet = netTransfers(anchor.date, transfers)
        return estimateDates(trend, anchor.date, start).mapNotNull { (date, point) ->
            val cum = cumulativePnl(date, positions, specs, spreads, closeOf) ?: return@mapNotNull null
            val equity = anchor.futuresEquity - (anchorCum - cum) - (anchorNet - netTransfers(date, transfers))
            TotalAssetSnapshot(
                date = date,
                futuresEquity = equity,
                cash = point.cashBalance.toWholeYuan(),
                stockValue = (point.totalAssets - point.cashBalance).toWholeYuan(),
                hasFuturesEquity = anchor.hasFuturesEquity,
                debt = DebtCalculator.totalDebt(debts, date),
                estimated = true
            )
        }
    }

    /** 要推估的日子：帳戶走勢有紀錄、在推估第一天以後（含）、在第一筆真實紀錄以前 */
    fun estimateDates(trend: List<AssetSnapshot>, anchorDate: LocalDate, start: LocalDate?): List<Pair<LocalDate, AssetSnapshot>> =
        trend.mapNotNull { point ->
            val date = runCatching { LocalDate.parse(point.date) }.getOrNull() ?: return@mapNotNull null
            if (date >= anchorDate || (start != null && date < start)) null else date to point
        }.sortedBy { it.first }

    /**
     * t 那天收盤後的累計損益；有開著的部位查不到收盤時 null。
     * 找不到契約設定的部位不算（同估算維持率）。
     */
    fun cumulativePnl(
        date: LocalDate,
        positions: List<FuturesPosition>,
        specs: List<FuturesContractSpec>,
        spreads: List<OptionSpread>,
        closeOf: (String, LocalDate) -> BigDecimal?
    ): Long? {
        val specByCode = specs.associateBy { it.code }
        var total = 0L
        for (position in positions) {
            if (date < position.openDate) continue
            val spec = specByCode[position.contractCode] ?: continue
            val closeDate = position.closeDate
            if (closeDate != null && date >= closeDate) {
                total += FuturesPnlCalculator.realized(position, spec.multiplier) ?: 0L
                continue
            }
            val symbol = proxySymbol(spec)
            val now = closeOf(symbol, date) ?: return null
            val atOpen = closeOf(symbol, position.openDate) ?: return null
            if (atOpen.signum() <= 0) return null
            val priceTimes100 = BigDecimal(position.openPriceTimes100)
                .multiply(now)
                .divide(atOpen, 0, RoundingMode.HALF_UP)
                .toLong()
            total += FuturesPnlCalculator.unrealized(position, priceTimes100, spec.multiplier)
        }
        total += spreads.filter { spread -> spread.closeDate?.let { it <= date } == true }.sumOf { it.realizedPnl ?: 0L }
        return total
    }

    /** t 那天以前（含）的期貨淨入金：入金 − 出金 */
    fun netTransfers(date: LocalDate, transfers: List<FuturesCashTransfer>): Long =
        transfers.filter { it.date <= date }.sumOf {
            when (it.direction) {
                FuturesCashTransferDirection.DEPOSIT -> it.amount
                FuturesCashTransferDirection.WITHDRAW -> -it.amount
            }
        }

    private fun Double.toWholeYuan(): Long = BigDecimal(this).setScale(0, RoundingMode.HALF_UP).toLong()
}
