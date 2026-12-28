package com.example.stock.core.domain.positionfile

import com.example.stock.core.data.TaiwanFinancialCalculator
import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.model.CostBasisMethod
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import java.time.Instant
import java.time.ZoneId
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 部位檔的內容：股數、平均成本、買進日要和 App 自己的庫存計算一致（代號、數字都是假的） */
class PositionFileContentTest {

    private val inventory = GetStockInventoryUseCase(TaiwanFinancialCalculator())
    private val buildRows = BuildPositionRowsUseCase(inventory)
    private val taipei = ZoneId.of("Asia/Taipei")
    private val writtenAt = Instant.parse("2026-01-31T09:05:07Z")

    private var nextId = 1L

    private fun tx(
        type: TransactionType, day: Int, price: Double, shares: Int,
        symbol: String = "0001", name: String = "測試一", fee: Double = 0.0, total: Double = 0.0
    ) = TransactionItem(
        id = nextId++, accountId = 1L, type = type, symbol = symbol, name = name, price = price, shares = shares,
        date = LocalDate(2026, 1, day), fee = fee, tax = 1.0, note = "", dividend = 0.0, total = total,
        participatingShares = 0
    )

    private fun buy(day: Int, price: Double, shares: Int, symbol: String = "0001", fee: Double = 0.0) =
        tx(TransactionType.BUY, day, price, shares, symbol, fee = fee)

    private fun sell(day: Int, price: Double, shares: Int, symbol: String = "0001") =
        tx(TransactionType.SELL, day, price, shares, symbol)

    private fun rows(vararg trades: TransactionItem, method: CostBasisMethod = CostBasisMethod.FIFO) =
        buildRows(trades.toList(), method)

    @Test
    fun `每種沖銷方式的股數和平均成本都和庫存計算相同`() {
        val trades = listOf(
            buy(2, 30.0, 2000, fee = 20.0),
            buy(5, 45.0, 1000, fee = 20.0),
            tx(TransactionType.STOCK_DIVIDEND, 8, 0.0, 300),
            sell(9, 50.0, 1000),
            buy(12, 40.0, 1000, fee = 20.0),
            sell(12, 41.0, 1000),
            tx(TransactionType.DIVIDEND, 15, 0.0, 0, total = 500.0),
            tx(TransactionType.CAPITAL_REDUCTION, 20, 0.0, -230, total = 2300.0)
        )
        CostBasisMethod.entries.forEach { method ->
            val expected = inventory(trades, method = method).positions.getValue("0001")
            val row = buildRows(trades, method).single()
            assertEquals(method.name, expected.shares, row.shares, 0.0)
            assertEquals(method.name, expected.avgCost, row.avgCost, 0.0)
        }
    }

    @Test
    fun `先進先出時賣完的批次不列買進日，現沖的那筆也不列`() {
        val row = rows(
            buy(2, 30.0, 1000), buy(5, 45.0, 1000), sell(9, 50.0, 1000),
            buy(12, 40.0, 1000), sell(12, 41.0, 1000)
        ).single()

        assertEquals(listOf(LocalDate(2026, 1, 5)), row.buyDates)
        assertEquals(1000.0, row.shares, 0.0)
        assertEquals(45.0, row.avgCost, 0.0001)
    }

    @Test
    fun `同一天買兩次只列一次買進日，由舊到新`() {
        val row = rows(buy(12, 40.0, 1000), buy(5, 45.0, 1000), buy(12, 41.0, 500)).single()
        assertEquals(listOf(LocalDate(2026, 1, 5), LocalDate(2026, 1, 12)), row.buyDates)
    }

    @Test
    fun `賣光的股票和現金交易不列，其餘照代號排`() {
        val result = rows(
            tx(TransactionType.DEPOSIT, 1, 0.0, 0, symbol = "", name = "", total = 100000.0),
            buy(2, 10.0, 1000, symbol = "0003"),
            buy(2, 10.0, 1000, symbol = "0002"),
            buy(2, 10.0, 1000, symbol = "0001"),
            sell(3, 11.0, 1000, symbol = "0002")
        )
        assertEquals(listOf("0001", "0003"), result.map { it.symbol })
    }

    @Test
    fun `檔案內容只有寫入時間、欄位名稱和持股`() {
        val text = PositionFileFormatter.format(
            listOf(
                PositionFileRow("0001", "測試一", 1500.0, 45.126, listOf(LocalDate(2026, 1, 5), LocalDate(2026, 1, 12))),
                PositionFileRow("0002", "測試,\"二\"", 1000000.0, 9.9, emptyList())
            ),
            writtenAt, taipei
        )
        assertEquals(
            """
            更新時間,2026-01-31 17:05:07 +08:00
            代號,名稱,股數,平均成本,買進日
            0001,測試一,1500,45.13,2026-01-05 2026-01-12
            0002,"測試,""二""${'"'},1000000,9.90,

            """.trimIndent(),
            text
        )
    }

    @Test
    fun `沒有持股時只有時間和欄位名稱`() {
        assertEquals(
            "更新時間,2026-01-31 17:05:07 +08:00\n代號,名稱,股數,平均成本,買進日\n",
            PositionFileFormatter.format(emptyList(), writtenAt, taipei)
        )
    }
}
