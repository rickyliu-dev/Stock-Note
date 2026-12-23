package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesCashTransfer
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection.DEPOSIT
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection.WITHDRAW
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.MarginRecord
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 輸入維持率之後的出入金（2026-12-23）：哪些已經在輸入的數字裡、哪些要加減 */
class MarginTransferCalculatorTest {

    private val day = LocalDate(2026, 12, 23)
    private val before = LocalDate(2026, 12, 20)
    private val after = LocalDate(2026, 12, 25)

    private fun transfer(id: Long, date: LocalDate, direction: FuturesCashTransferDirection, amount: Long) = FuturesCashTransfer(
        id = id, date = date, direction = direction, amount = amount, cashAccountId = 1L, coreTransactionId = null
    )

    private fun record(net: Long? = null, ids: Set<Long>? = null) = MarginRecord(
        date = day, equity = 90_000L, originalMarginTotal = 30_000L, netTransfersAtRecord = net, transferIdsAtRecord = ids
    )

    @Test
    fun `淨入金 = 入金 − 出金`() {
        assertEquals(
            35_000L,
            MarginTransferCalculator.net(
                listOf(
                    transfer(1L, day, DEPOSIT, 50_000L),
                    transfer(2L, day, WITHDRAW, 12_000L),
                    transfer(3L, day, WITHDRAW, 3_000L)
                )
            )
        )
    }

    @Test
    fun `只算輸入之後才記的 同一天先記的不重複扣`() {
        val transfers = listOf(
            transfer(1L, day, WITHDRAW, 5_000L), // 輸入前就記了
            transfer(2L, day, WITHDRAW, 7_000L), // 同一天、輸入後才記
            transfer(3L, after, DEPOSIT, 2_000L)
        )
        assertEquals(-5_000L, MarginTransferCalculator.changeSince(record(net = -5_000L, ids = setOf(1L)), transfers))
    }

    @Test
    fun `輸入後才補記 日期比輸入日期早的不算`() {
        val transfers = listOf(transfer(1L, before, WITHDRAW, 5_000L), transfer(2L, day, WITHDRAW, 1_000L))
        assertEquals(-1_000L, MarginTransferCalculator.changeSince(record(net = 0L, ids = emptySet()), transfers))
    }

    @Test
    fun `修改或刪除輸入前就記的那筆 不影響輸入的數字`() {
        val record = record(net = -5_000L, ids = setOf(1L))
        assertEquals(0L, MarginTransferCalculator.changeSince(record, listOf(transfer(1L, day, WITHDRAW, 6_000L))))
        assertEquals(0L, MarginTransferCalculator.changeSince(record, emptyList()))
    }

    @Test
    fun `v36 以前的紀錄沒有 id 用淨入金相減`() {
        val transfers = listOf(transfer(1L, before, DEPOSIT, 50_000L), transfer(2L, day, WITHDRAW, 10_112L))
        assertEquals(-10_112L, MarginTransferCalculator.changeSince(record(net = 50_000L), transfers))
    }

    @Test
    fun `更舊的紀錄什麼都沒存 只算輸入日期之後的`() {
        val transfers = listOf(
            transfer(1L, before, WITHDRAW, 1_000L), transfer(2L, day, WITHDRAW, 2_000L), transfer(3L, after, WITHDRAW, 4_000L)
        )
        assertEquals(-4_000L, MarginTransferCalculator.changeSince(record(), transfers))
    }
}
