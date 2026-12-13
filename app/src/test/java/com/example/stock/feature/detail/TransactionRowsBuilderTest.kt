package com.example.stock.feature.detail

import com.example.stock.core.domain.lot.OpenLot
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionRowsBuilderTest {

    private fun tx(id: Long, type: TransactionType, shares: Int = 1000) = TransactionItem(
        id = id,
        accountId = 1L,
        type = type,
        symbol = "2880",
        name = "華南金",
        price = 30.0,
        shares = shares,
        date = LocalDate(2026, 1, id.toInt()),
        fee = 0.0,
        tax = 0.0,
        note = "",
        dividend = 0.0,
        total = 0.0,
        participatingShares = 0
    )

    // 依資料庫順序 (新到舊)：股息、賣出、兩筆買入，第一筆買入已被先進先出全部沖掉
    private val transactions = listOf(
        tx(4, TransactionType.DIVIDEND),
        tx(3, TransactionType.SELL, shares = 1400),
        tx(2, TransactionType.BUY),
        tx(1, TransactionType.BUY)
    )
    private val openLots = listOf(OpenLot(buyId = 2, shares = 600.0, unitCost = 30.0))

    @Test
    fun `累積模式列出全部紀錄，沒有剩餘資訊`() {
        val rows = TransactionRowsBuilder.build(transactions, openLots, inventoryMode = false)

        assertEquals(listOf(4L, 3L, 2L, 1L), rows.map { it.transaction.id })
        assertTrue(rows.all { it.holding == null })
    }

    @Test
    fun `庫存模式只列還在手上的買入，帶剩餘股數與成本`() {
        val rows = TransactionRowsBuilder.build(transactions, openLots, inventoryMode = true)

        assertEquals(listOf(2L), rows.map { it.transaction.id })
        assertEquals(600.0, rows.single().holding!!.shares, 0.0001)
        assertEquals(18000.0, rows.single().holding!!.cost, 0.0001)
    }

    @Test
    fun `庫存模式保留原本的排序`() {
        val lots = listOf(
            OpenLot(buyId = 1, shares = 1000.0, unitCost = 30.0),
            OpenLot(buyId = 2, shares = 400.0, unitCost = 30.0)
        )
        val rows = TransactionRowsBuilder.build(transactions, lots, inventoryMode = true)

        assertEquals(listOf(2L, 1L), rows.map { it.transaction.id })
    }

    @Test
    fun `全部賣光時庫存模式沒有任何紀錄`() {
        val rows = TransactionRowsBuilder.build(transactions, emptyList(), inventoryMode = true)
        assertTrue(rows.isEmpty())
    }

    @Test
    fun `批次 id 對到的不是買入就不列`() {
        val rows = TransactionRowsBuilder.build(
            transactions,
            listOf(OpenLot(buyId = 3, shares = 100.0, unitCost = 30.0)),
            inventoryMode = true
        )
        assertTrue(rows.isEmpty())
        assertNull(rows.firstOrNull())
    }
}
