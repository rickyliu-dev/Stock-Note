package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.HedgeCashAccountConfig
import com.example.stock.core.domain.hedge.model.HedgeCashAccountRow
import com.example.stock.core.domain.hedge.model.SpotAccount
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 參與避險的現金帳戶（卡 29，架構 5.10、6.9「現金合計」）。
 * 只有新台幣、有開現金管理的帳戶能勾；沒設定過的帳戶視為不勾。
 */
object HedgeCashAccountCalculator {

    const val REASON_NOT_TWD = "非新台幣帳戶，不計入避險"
    const val REASON_NO_CASH_MANAGEMENT = "沒有開現金管理"

    /**
     * @param cashBalances 帳戶 id → 核心算出的現金餘額；沒有的帳戶當 0
     */
    fun rows(
        accounts: List<SpotAccount>,
        cashBalances: Map<Long, BigDecimal>,
        configs: List<HedgeCashAccountConfig>
    ): List<HedgeCashAccountRow> {
        val includedIds = configs.filter { it.includeInPool }.map { it.accountId }.toSet()
        return accounts.map { account ->
            val reason = when {
                !account.isHedgeCurrency -> REASON_NOT_TWD
                !account.cashManagementEnabled -> REASON_NO_CASH_MANAGEMENT
                else -> null
            }
            HedgeCashAccountRow(
                accountId = account.id,
                name = account.name,
                currency = account.currency,
                cashBalance = if (account.cashManagementEnabled) cashBalances[account.id] ?: BigDecimal.ZERO else null,
                included = reason == null && account.id in includedIds,
                disabledReason = reason
            )
        }
    }

    /** 現金合計 = 勾選的帳戶現金加總，先加總再四捨五入到元 */
    fun cashTotal(rows: List<HedgeCashAccountRow>): Long =
        rows.filter { it.included }
            .fold(BigDecimal.ZERO) { sum, row -> sum.add(row.cashBalance ?: BigDecimal.ZERO) }
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
}
