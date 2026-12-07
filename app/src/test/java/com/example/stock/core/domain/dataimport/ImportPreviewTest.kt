package com.example.stock.core.domain.dataimport

import com.example.stock.core.data.TaiwanFinancialCalculator
import com.example.stock.core.domain.model.CostBasisMethod
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.feature.setting.dataimport.ImportPreviewUiState
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 卡 2a：疑似重複、要寫入的交易、匯入後的每檔結果 */
class ImportPreviewTest {

    private val estimator = object : ImportFeeEstimator {
        override fun estimateFee(subtotal: Double) = 0.0
        override fun estimateTax(symbol: String, subtotal: Double) = 0.0
    }
    private val buildSummary = BuildImportSummaryUseCase(GetStockInventoryUseCase(TaiwanFinancialCalculator()))

    private fun existingBuy(id: Long, price: Double, shares: Int, day: Int = 1) = TransactionItem(
        id = id,
        accountId = 3L,
        type = TransactionType.BUY,
        symbol = "0050",
        name = "元大台灣50",
        price = price,
        shares = shares,
        date = LocalDate(2026, 1, day),
        fee = 0.0,
        note = "",
        dividend = 0.0,
        total = price * shares,
        participatingShares = 0
    )

    private fun parse(text: String) = ImportCsvParser.parse(text, estimator)

    @Test
    fun `與帳戶既有交易相同的列是疑似重複`() {
        val rows = parse("type,symbol,name,price,shares,date,fee\nBUY,0050,元大台灣50,100,1000,2026-01-01,0")

        val duplicates = ImportDuplicateDetector.find(listOf(existingBuy(id = 1L, price = 100.0, shares = 1000)), rows)

        assertEquals(setOf(2), duplicates)
    }

    @Test
    fun `同一檔內兩列相同 第二列是疑似重複 第一列不是`() {
        val rows = parse(
            "type,symbol,name,price,shares,date,fee\n" +
                "BUY,0050,元大台灣50,100,1000,2026-03-05,0\n" +
                "BUY,0050,元大台灣50,100,1000,2026-03-05,0\n" +
                "BUY,0050,元大台灣50,101,1000,2026-03-05,0"
        )

        assertEquals(setOf(3), ImportDuplicateDetector.find(emptyList(), rows))
    }

    @Test
    fun `要寫入的交易 依檔案順序 排除的列不寫 帳戶設成選的帳戶`() {
        val rows = parse(
            "type,symbol,name,price,shares,date,fee\n" +
                "BUY,0050,元大台灣50,100,1000,2026-03-05,0\n" +
                "XX,0050,元大台灣50,100,1000,2026-03-05,0\n" +
                "SELL,0050,元大台灣50,110,500,2026-03-05,0\n" +
                "BUY,0050,元大台灣50,90,100,2026-03-06,0"
        )

        val items = ImportPlanner.itemsToImport(rows, excludedLines = setOf(5), accountId = 7L)

        assertEquals(listOf(TransactionType.BUY, TransactionType.SELL), items.map { it.type })
        assertTrue(items.all { it.accountId == 7L && it.id == 0L })
    }

    @Test
    fun `既有 1000 股 0050 成本 100 再匯入買進 1000 股 120 手續費 171 匯入後持股 2000 平均成本 110_0855`() {
        val rows = parse("type,symbol,name,price,shares,date,fee\nBUY,0050,元大台灣50,120,1000,2026-03-05,171")
        val toImport = ImportPlanner.itemsToImport(rows, emptySet(), accountId = 3L)

        val summary = buildSummary(listOf(existingBuy(id = 1L, price = 100.0, shares = 1000)), toImport, CostBasisMethod.AVERAGE_COST).single()

        assertEquals("0050", summary.symbol)
        assertEquals(1, summary.importedCount)
        assertEquals(2_000.0, summary.shares, 0.0)
        assertEquals(220_171.0, summary.totalCost, 1e-6)
        assertEquals(110.0855, summary.avgCost, 1e-9)
    }

    @Test
    fun `同一天先買後賣 寫入順序與檔案順序相同 匯入後持股歸零並有已實現損益`() {
        val text = requireNotNull(javaClass.classLoader?.getResource("import/same-day.csv")).readText()
        val toImport = ImportPlanner.itemsToImport(parse(text), emptySet(), accountId = 3L)

        assertEquals(listOf(TransactionType.BUY, TransactionType.SELL), toImport.map { it.type })

        val summary = buildSummary(emptyList(), toImport, CostBasisMethod.AVERAGE_COST).single()
        assertEquals(0.0, summary.shares, 0.0)
        assertTrue(summary.realizedProfit > 0.0)
    }

    @Test
    fun `匯入的交易排在同一天既有交易之後`() {
        // 既有：1/1 買 1000 股；匯入：1/1 賣 1000 股。賣出要排在既有的買進之後才賣得掉
        val rows = parse("type,symbol,name,price,shares,date,fee,tax\nSELL,0050,元大台灣50,110,1000,2026-01-01,0,0")
        val toImport = ImportPlanner.itemsToImport(rows, emptySet(), accountId = 3L)

        val summary = buildSummary(listOf(existingBuy(id = 50L, price = 100.0, shares = 1000)), toImport, CostBasisMethod.AVERAGE_COST).single()

        // 如果賣出排到買進之前，會賣不掉、持股還是 1,000
        assertEquals(0.0, summary.shares, 0.0)
        assertTrue(summary.realizedProfit > 0.0)
    }

    @Test
    fun `全部是錯誤列時不能按匯入`() {
        val rows = parse("type,symbol,name,price,shares,date\nXX,0050,元大台灣50,100,1000,2026-03-05")
        val state = ImportPreviewUiState(selectedAccountId = 1L, rows = rows)

        assertEquals(0, state.importCount)
        assertFalse(state.canImport)
    }

    @Test
    fun `有成功的列且選了帳戶時可以匯入 疑似重複被排除後不算在匯入筆數`() {
        val rows = parse(
            "type,symbol,name,price,shares,date,fee\n" +
                "BUY,0050,元大台灣50,100,1000,2026-03-05,0\n" +
                "BUY,0050,元大台灣50,100,1000,2026-03-05,0"
        )
        val state = ImportPreviewUiState(selectedAccountId = 1L, rows = rows, duplicateLines = setOf(3), excludedLines = setOf(3))

        assertEquals(1, state.importCount)
        assertTrue(state.canImport)
    }
}
