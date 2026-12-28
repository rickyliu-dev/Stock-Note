package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesCashTransfer
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.FuturesCashTransferRow
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 期貨出入金照月份分組（2026-12-28）。 */
class FuturesCashTransferGroupingTest {

    private fun row(id: Long, date: String, direction: FuturesCashTransferDirection, amount: Long, reward: Long = 0L) =
        FuturesCashTransferRow(
            transfer = FuturesCashTransfer(
                id = id,
                date = LocalDate.parse(date),
                direction = direction,
                amount = amount,
                cashAccountId = 1L,
                coreTransactionId = id,
                rewardAmount = reward
            ),
            accountName = "長期投資",
            isCoreTransactionMissing = false
        )

    @Test
    fun `照月份分組 新的在前 入金和出金分開合計`() {
        val groups = FuturesCashTransferGrouping.group(
            listOf(
                row(5, "2027-01-04", FuturesCashTransferDirection.DEPOSIT, 5_000L),
                row(4, "2026-12-28", FuturesCashTransferDirection.DEPOSIT, 20_000L),
                row(3, "2026-12-23", FuturesCashTransferDirection.WITHDRAW, 11_000L, reward = 1_100L),
                row(2, "2026-12-17", FuturesCashTransferDirection.DEPOSIT, 13_000L),
                row(1, "2026-10-08", FuturesCashTransferDirection.WITHDRAW, 2_374L)
            )
        )
        assertEquals(listOf("202701", "202612", "202610"), groups.map { it.month })
        assertEquals(listOf(4L, 3L, 2L), groups[1].rows.map { it.transfer.id })
        assertEquals(33_000L, groups[1].deposit)
        // 空單取利算整筆出金，含轉進獎勵帳戶的部分
        assertEquals(11_000L, groups[1].withdraw)
        assertEquals(0L, groups[2].deposit)
        assertEquals(2_374L, groups[2].withdraw)
    }

    @Test
    fun `沒有紀錄是空的`() {
        assertEquals(emptyList<FuturesCashTransferMonthGroup>(), FuturesCashTransferGrouping.group(emptyList()))
    }
}
