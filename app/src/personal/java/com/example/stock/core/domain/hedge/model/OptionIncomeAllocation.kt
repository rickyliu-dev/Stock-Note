package com.example.stock.core.domain.hedge.model

/**
 * 收租的資金分配（卡 57，2026-12-14 決定，取代追蹤表的 50/50），由 OptionIncomeAllocationCalculator 算。
 *
 * 三筆錢（2026-12-23 起；每筆照記錄當時的比例，設定改比例不影響以前的）：
 * 1. 取利可用：突破點位後賣現貨取利，先扣這組的最大虧損當「預留金」，剩下的分「可花」和「買回現貨」。
 * 2. 退回的預留金：平倉後沒用到的預留金，照平倉當時的取利可花比例分「可花」和「買回現貨」。
 * 3. 租金：沒被突破的結算損益，分「留存」「買回現貨」「可花」（預設各 1/3）。
 *    留存是下次虧損的準備：超過預留金的虧損先從留存扣。
 * v36 以前平倉的組照舊規則：退回的預留金算進租金一起分三份（[legacyReserveInRent]）。
 * 捐款從可花的錢裡出，不照比例自動分。
 *
 * @param takeProfitTotal 取利實收合計（元）
 * @param reserved 預留金（元）：未平倉、已取利的組，各自 min(取利, 最大虧損) 的合計
 * @param takeProfitSplits 取利可用（每組取利 − 預留金），照比例分組，用得早的在前
 * @param reserveSplits 退回的預留金，照比例分組，用得早的在前
 * @param rentSplits 分三份的錢，照比例分組，用得早的在前
 * @param legacyReserveInRent [rentSplits] 裡有多少是舊規則退回的預留金（元）
 * @param lossBeyondReserve 超過預留金的虧損（元，≥ 0）= 已平倉各組 max(0, −(預留金 ＋ 已實現損益)) 的合計
 * @param lossReserveCleared 已經歸零的虧損準備（元，≥ 0，2026-12-24），最多清到留存那麼多
 * @param spent 累計可花紀錄（不含捐款）
 * @param donatedTotal 累計捐款（從可花出）
 * @param boughtBack 累計買回現貨紀錄（2026-12-30 起不再新增，只剩以前記的）
 * @param donation 今年的捐款進度
 */
data class OptionIncomeAllocation(
    val takeProfitTotal: Long,
    val reserved: Long,
    val takeProfitSplits: List<OptionSpendSplit>,
    val reserveSplits: List<OptionSpendSplit>,
    val rentSplits: List<OptionRentSplit>,
    val legacyReserveInRent: Long,
    val lossBeyondReserve: Long,
    val spent: Long,
    val donatedTotal: Long,
    val boughtBack: Long,
    val donation: OptionDonationProgress,
    val lossReserveCleared: Long = 0L
) {
    val takeProfitAvailable: Long get() = takeProfitSplits.sumOf { it.amount }
    val takeProfitSpend: Long get() = takeProfitSplits.sumOf { it.spend }
    val takeProfitBuyBack: Long get() = takeProfitSplits.sumOf { it.buyBack }

    /** 退回的預留金（照取利比例分的，不含舊規則） */
    val reserveReturn: Long get() = reserveSplits.sumOf { it.amount }
    val reserveSpend: Long get() = reserveSplits.sumOf { it.spend }
    val reserveBuyBack: Long get() = reserveSplits.sumOf { it.buyBack }

    /** 分三份的錢：租金，加上 [legacyReserveInRent] */
    val rentTotal: Long get() = rentSplits.sumOf { it.amount }
    val rentKeep: Long get() = rentSplits.sumOf { it.keep }
    val rentBuyBack: Long get() = rentSplits.sumOf { it.buyBack }
    val rentSpend: Long get() = rentSplits.sumOf { it.spend }

    /** 虧損準備餘額 = 留存 − 超過預留金的虧損 − 已歸零；負數代表準備不夠，差額要從現貨取利補 */
    val lossReserveBalance: Long get() = rentKeep - lossBeyondReserve - lossReserveCleared

    /** 可花應得 */
    val spendShare: Long get() = takeProfitSpend + reserveSpend + rentSpend

    /** 買回現貨應得 */
    val buyBackShare: Long get() = takeProfitBuyBack + reserveBuyBack + rentBuyBack

    /** 可花欠額 = 應得 − 已花 − 已捐；負數代表多花了 */
    val spendOwed: Long get() = spendShare - spent - donatedTotal

    /**
     * 滾回備用金池的錢（2026-12-30，原本叫買回欠額）= 分給買回的 − 改版前已經買回的。只讓他知道池子裡多了哪些錢，不是要還的欠額；
     * 之後從池子買現貨不會再扣它。能買多少看 ReservePool.buyable。負數代表以前買回的比分到的多
     */
    val rolledIntoPool: Long get() = buyBackShare - boughtBack
}
