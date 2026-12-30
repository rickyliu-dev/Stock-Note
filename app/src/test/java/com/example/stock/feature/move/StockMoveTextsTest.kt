package com.example.stock.feature.move

import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.stockmove.StockMoveTestLedger
import com.example.stock.core.domain.stockmove.StockMoveTestLedger.Companion.NEW
import com.example.stock.core.domain.stockmove.StockMoveTestLedger.Companion.OLD
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 換帳戶確認視窗說的話（2026-12-30） */
class StockMoveTextsTest {

    private val ledger = StockMoveTestLedger()
    private val today = LocalDate(2026, 12, 30)

    @Test
    fun `說清楚補幾筆 移回來時說抵掉幾筆`() = runTest {
        ledger.add(OLD, TransactionType.DEPOSIT, LocalDate(2026, 1, 5), total = 100_000.0)
        ledger.buy(OLD, "1111", LocalDate(2026, 2, 3), price = 100.0, shares = 100)
        ledger.buy(OLD, "1111", LocalDate(2026, 3, 3), price = 100.0, shares = 100)

        val (out, _) = ledger.move(OLD, NEW, today) { it.symbol == "1111" }
        assertEquals(
            listOf("App 會在原本的交易日補上出金或入金：「舊帳戶」2 筆、「新帳戶」2 筆，備註寫「換帳戶」。之後移回來會自動抵掉。"),
            StockMoveTexts.cashLines(out)
        )

        val (back, _) = ledger.move(NEW, OLD, today) { it.symbol == "1111" }
        assertEquals(listOf("之前移動時補的現金紀錄，這次會抵掉 4 筆。"), StockMoveTexts.cashLines(back))
    }

    @Test
    fun `沒開現金管理就不用說 選到入金時說會連錢搬過去`() = runTest {
        listOf(OLD, NEW).forEach { ledger.setAccount(ledger.account(it).copy(isCashManagementEnabled = false)) }
        ledger.add(OLD, TransactionType.DEPOSIT, LocalDate(2026, 1, 5), total = 100_000.0)
        ledger.buy(OLD, "1111", LocalDate(2026, 2, 3), price = 100.0, shares = 100)

        val (plan, _) = ledger.move(OLD, NEW, today) { true }
        assertEquals(listOf("選到的 1 筆入金、出金或調整會連錢一起搬過去。"), StockMoveTexts.cashLines(plan))
    }
}
