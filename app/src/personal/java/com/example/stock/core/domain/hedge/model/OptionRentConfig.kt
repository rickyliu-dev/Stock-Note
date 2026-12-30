package com.example.stock.core.domain.hedge.model

/**
 * 選擇權收租的參數（卡 57，hedge.db 的 option_rent_config，固定一列）。沒有資料列時用 [DEFAULT]。
 * 三個分配比例只給之後記錄的取利和平倉用；記錄時抄一份存在那組價差上，改設定不影響以前的（2026-12-23）。
 *
 * @param pointValue 每點金額（元）：台指選擇權 50
 * @param strikeDistanceBp 履約價距離幅度：100 bp = 1%
 * @param lossShareBp 虧損佔比上限（最大虧損 ÷ 長方獲利）：3333 bp ≈ 1/3
 * @param takeProfitMultipleTimes100 取利倍數 ×100：建議取利 = 這組最大虧損 × 倍數；200 = 2 倍（2026-12-14 決定，小量試做先用 2 倍）
 * @param takeProfitSpendBp 取利可用（扣掉預留金後）和平倉退回的預留金裡「可花」的比例，其餘買回現貨：5000 bp = 50%
 * @param rentKeepBp 租金（沒被突破的結算損益）裡留著當下次虧損準備的比例：3333 bp ≈ 1/3
 * @param rentBuyBackBp 租金裡買回現貨的比例：3333 bp ≈ 1/3；可花拿剩下的（≈ 1/3）
 * @param donationYearlyTarget 每年捐款目標（元）：3,600，從收租可花的錢裡捐（2026-12-14 決定，之後再調）
 * @param strikeIntervalPoints 履約價間距（點）：建議 SC／SP 取整用，預設 50（2026-12-15 Ricky：改成可調）
 * @param feeWednesday 週三選每口手續費（元）：18（2026-12-30 Ricky：國泰）。三種手續費只給之後新增的組用，每組記著開倉當時的
 * @param feeFriday 週五選每口手續費（元）：12
 * @param feeMonthly 月選每口手續費（元）：12
 * @param donationStartYear 捐款從哪一年開始算；null = 今年。今年早於這一年時，捐款卡顯示這一年的目標與已撥（2026-12-15：2026 已捐過，先存 2027）
 */
data class OptionRentConfig(
    val pointValue: Long = 50L,
    val strikeDistanceBp: Long = 100L,
    val lossShareBp: Long = 3333L,
    val takeProfitMultipleTimes100: Long = 200L,
    val takeProfitSpendBp: Long = 5000L,
    val rentKeepBp: Long = 3333L,
    val rentBuyBackBp: Long = 3333L,
    val donationYearlyTarget: Long = 3_600L,
    val strikeIntervalPoints: Long = 50L,
    val donationStartYear: Int? = null,
    val feeWednesday: Long = 18L,
    val feeFriday: Long = 12L,
    val feeMonthly: Long = 12L
) {
    /** 捐款進度算哪一年：今年和起始年取較晚的 */
    fun donationYear(currentYear: Int): Int = maxOf(currentYear, donationStartYear ?: currentYear)

    /** 租金裡可花的比例 = 100% − 留存 − 買回 */
    val rentSpendBp: Long get() = 10_000L - rentKeepBp - rentBuyBackBp

    /** 現在設定的每口手續費（元） */
    fun feePerLot(kind: OptionExpiryKind): Long = when (kind) {
        OptionExpiryKind.WEDNESDAY -> feeWednesday
        OptionExpiryKind.FRIDAY -> feeFriday
        OptionExpiryKind.MONTHLY -> feeMonthly
    }

    companion object {
        val DEFAULT = OptionRentConfig()
    }
}
