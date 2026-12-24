package com.example.stock.core.domain.totalasset

import com.example.stock.core.domain.debt.DebtCalculator
import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.hedge.model.SpotAccount
import com.example.stock.core.domain.hedge.model.SpotHolding
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.datetime.LocalDate

/**
 * 算某一天的整體資產（2026-12-18，純計算）。
 *
 * 帳戶是多選：之後的「多帳戶整體走勢」也可以沿用同一個選擇。
 * 沒有匯率資料，所以只有新台幣帳戶能選（同避險基礎的做法）。
 */
object TotalAssetCalculator {

    /** 可以選的帳戶：新台幣帳戶 */
    fun selectableAccounts(accounts: List<SpotAccount>): List<SpotAccount> =
        accounts.filter { it.isHedgeCurrency }

    /**
     * 實際採用的帳戶 id。
     * @param selected 存起來的選擇；null 代表還沒選過，預設全部新台幣帳戶（之後新增的帳戶也自動算進去）
     */
    fun effectiveAccountIds(accounts: List<SpotAccount>, selected: Set<Long>?): Set<Long> {
        val selectable = selectableAccounts(accounts).map { it.id }.toSet()
        return if (selected == null) selectable else selected intersect selectable
    }

    /**
     * @param futuresEquity 期貨權益數；null 代表還沒有任何權益數紀錄，當 0 算並標示
     * @param debt 質押＋貸款剩餘合計（2026-12-18）；不分帳戶，全部負債都算
     * @param otherAssets 自己新增的其他資產那天的合計（2026-12-24）；不受帳戶選擇影響
     */
    fun compute(
        date: LocalDate,
        accounts: List<SpotAccount>,
        holdings: List<SpotHolding>,
        cashBalances: Map<Long, BigDecimal>,
        selected: Set<Long>?,
        futuresEquity: Long?,
        debt: Long? = null,
        otherAssets: Long = 0L
    ): TotalAssetSnapshot {
        val ids = effectiveAccountIds(accounts, selected)
        val cashAccounts = accounts.filter { it.id in ids && it.cashManagementEnabled }.map { it.id }
        val cash = cashAccounts.fold(BigDecimal.ZERO) { sum, id -> sum + (cashBalances[id] ?: BigDecimal.ZERO) }
        val stockValue = holdings
            .filter { it.accountId in ids && it.isHedgeCurrency && it.shares.signum() > 0 }
            .fold(BigDecimal.ZERO) { sum, h -> sum + h.shares * h.price }
        return TotalAssetSnapshot(
            date = date,
            futuresEquity = futuresEquity ?: 0L,
            cash = cash.toWholeYuan(),
            stockValue = stockValue.toWholeYuan(),
            hasFuturesEquity = futuresEquity != null,
            debt = debt,
            otherAssets = otherAssets
        )
    }

    /**
     * v26 以前存的紀錄、沒填負債的手動紀錄沒有負債（debt = null）：用現在的負債紀錄推回那天的剩餘（2026-12-18）。
     * 貸款照攤還算得準；質押用現在的借款金額，借款日以後都算。
     */
    fun fillMissingDebt(snapshots: List<TotalAssetSnapshot>, records: List<DebtRecord>): List<TotalAssetSnapshot> =
        snapshots.map { if (it.debt != null) it else it.copy(debt = DebtCalculator.totalDebt(records, it.date), debtEstimated = true) }

    private fun BigDecimal.toWholeYuan(): Long = setScale(0, RoundingMode.HALF_UP).toLong()
}
