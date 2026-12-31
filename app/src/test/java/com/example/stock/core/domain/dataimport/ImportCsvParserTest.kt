package com.example.stock.core.domain.dataimport

import com.example.stock.core.domain.model.TransactionType
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 卡 2a：CSV 逐列解析。樣本放在 app/src/test/resources/import/ */
class ImportCsvParserTest {

    /** 測試用的補算：手續費固定 20 元，證交稅 = 成交金額 × 0.1% */
    private val estimator = object : ImportFeeEstimator {
        override fun estimateFee(subtotal: Double) = 20.0
        override fun estimateTax(symbol: String, subtotal: Double) = subtotal * 0.001
    }

    private fun resource(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("import/$name")) { "找不到樣本 $name" }.readText()

    private fun parse(text: String) = ImportCsvParser.parse(text, estimator)

    @Test
    fun `正常檔的買 賣 現金股息 股票股利全部成功 欄位值正確`() {
        val rows = parse(resource("normal.csv"))

        assertEquals(4, rows.size)
        assertTrue(rows.all { it is ImportedRow.Valid })
        val items = rows.map { (it as ImportedRow.Valid).item }

        val buy = items[0]
        assertEquals(TransactionType.BUY, buy.type)
        assertEquals("0050", buy.symbol)
        assertEquals(150.5, buy.price, 0.0)
        assertEquals(1000, buy.shares)
        assertEquals(LocalDate(2026, 3, 5), buy.date)
        assertEquals(214.0, buy.fee, 0.0)
        assertEquals(150_714.0, buy.total, 0.0)

        val sell = items[1]
        assertEquals("00685L", sell.symbol)
        assertEquals(TransactionType.SELL, sell.type)
        // 20 × 500 − 14 − 10
        assertEquals(9_976.0, sell.total, 0.0)

        val dividend = items[2]
        assertEquals(TransactionType.DIVIDEND, dividend.type)
        assertEquals(490.0, dividend.total, 0.0)
        assertEquals(500.0, dividend.dividend, 0.0)

        val stockDividend = items[3]
        assertEquals(TransactionType.STOCK_DIVIDEND, stockDividend.type)
        assertEquals(20, stockDividend.shares)
        assertEquals(20, stockDividend.participatingShares)
    }

    @Test
    fun `未知類型 日期錯 代號空白 欄位數不對各自是錯誤列 其他列照常成功`() {
        val rows = parse(resource("errors.csv"))

        val errors = rows.filterIsInstance<ImportedRow.Invalid>()
        assertEquals(listOf(2, 3, 4, 5), errors.map { it.lineNumber })
        assertTrue(errors[0].reason.contains("不認得的交易類型"))
        assertTrue(errors[1].reason.contains("日期"))
        assertTrue(errors[2].reason.contains("代號"))
        assertTrue(errors[3].reason.contains("欄位數"))

        val valid = rows.filterIsInstance<ImportedRow.Valid>()
        assertEquals(listOf(6), valid.map { it.lineNumber })
    }

    @Test
    fun `未知類型不再猜成買入`() {
        val rows = parse("type,symbol,name,price,shares,date\nTRANSFER,0050,元大台灣50,150,1000,2026-03-05")

        assertTrue(rows.single() is ImportedRow.Invalid)
    }

    @Test
    fun `手續費與稅留空時補算並標示 有填 0 就照 0`() {
        val rows = parse(resource("estimate.csv")).map { it as ImportedRow.Valid }

        val buy = rows[0]
        assertTrue(buy.feeEstimated)
        assertEquals(20.0, buy.item.fee, 0.0)
        assertEquals(100_020.0, buy.item.total, 0.0)

        val sell = rows[1]
        assertTrue(sell.feeEstimated)
        assertTrue(sell.taxEstimated)
        assertEquals(20.0, sell.item.fee, 0.0)
        assertEquals(10.0, sell.item.tax, 0.0)
        assertEquals(9_970.0, sell.item.total, 0.0)

        val zeroFee = rows[2]
        assertFalse(zeroFee.feeEstimated)
        assertEquals(0.0, zeroFee.item.fee, 0.0)
    }

    @Test
    fun `買入沒填手續費但有 total 時從 total 反推 不用設定補算`() {
        val row = parse("type,symbol,name,price,shares,date,fee,tax,note,dividend,total\nBUY,00685L,群益臺灣加權正2,153.1,150,2026-03-09,,,,,22974")
            .single() as ImportedRow.Valid

        // 22,974 − 153.1 × 150（22,965）
        assertEquals(9.0, row.item.fee, 0.0)
        assertEquals(22_974.0, row.item.total, 0.0)
        assertTrue(row.feeFromTotal)
        assertFalse(row.feeEstimated)
    }

    @Test
    fun `台股買入反推的手續費到元 成交金額先去掉小數`() {
        val row = parse("type,symbol,name,price,shares,date,fee,tax,note,dividend,total\nBUY,00685L,群益臺灣加權正2,11.18,268,2026-10-30,,,,,2997")
            .single() as ImportedRow.Valid

        // 11.18 × 268 = 2,996.24 → 2,996，付 2,997，手續費 1
        assertEquals(1.0, row.item.fee, 0.0)
    }

    @Test
    fun `賣出沒填手續費與稅但有 total 時 稅照規則算 剩下的是手續費`() {
        val row = parse("type,symbol,name,price,shares,date,fee,tax,note,dividend,total\nSELL,00685L,群益臺灣加權正2,10.44,5000,2026-11-13,,,,,52128")
            .single() as ImportedRow.Valid

        // 扣除額 = 52,200 − 52,128 = 72；測試用的稅 = 52,200 × 0.1% = 52.2 → 手續費 19.8
        assertEquals(52.2, row.item.tax, 1e-9)
        assertEquals(19.8, row.item.fee, 1e-9)
        assertEquals(52_128.0, row.item.total, 0.0)
        assertTrue(row.feeFromTotal)
        assertTrue(row.taxFromTotal)
    }

    @Test
    fun `賣出的規則稅比實際扣除還多時 稅以實際扣除為上限 手續費為 0`() {
        val row = parse("type,symbol,name,price,shares,date,fee,tax,note,dividend,total\nSELL,0050,元大台灣50,100,1000,2026-03-06,,,,,99990")
            .single() as ImportedRow.Valid

        // 扣除額 10，測試用的稅 100 → 稅取 10，手續費 0
        assertEquals(10.0, row.item.tax, 0.0)
        assertEquals(0.0, row.item.fee, 0.0)
    }

    @Test
    fun `賣出有填稅沒填手續費時 手續費等於扣除額減稅`() {
        val row = parse("type,symbol,name,price,shares,date,fee,tax,note,dividend,total\nSELL,0050,元大台灣50,100,1000,2026-03-06,,100,,,99870")
            .single() as ImportedRow.Valid

        assertEquals(100.0, row.item.tax, 0.0)
        assertEquals(30.0, row.item.fee, 0.0)
        assertTrue(row.feeFromTotal)
        assertFalse(row.taxFromTotal)
    }

    @Test
    fun `買入的 total 比價格乘股數還少 賣出的 total 比價格乘股數還多 都是錯誤`() {
        val rows = parse(
            "type,symbol,name,price,shares,date,fee,tax,note,dividend,total\n" +
                "BUY,0050,元大台灣50,100,1000,2026-03-05,,,,,99000\n" +
                "SELL,0050,元大台灣50,100,1000,2026-03-06,,,,,101000"
        )

        assertTrue(rows.all { it is ImportedRow.Invalid })
    }

    @Test
    fun `整行被雙引號包住時拿掉外層引號照常解析`() {
        val rows = parse(
            "\"type,symbol,name,price,shares,date,fee,tax,note,dividend,total,participatingShares\"\n" +
                "\"BUY,00685L,群益臺灣加權正2,153.1,150,2026-03-09,,,,,22974,\""
        )

        val item = (rows.single() as ImportedRow.Valid).item
        assertEquals("00685L", item.symbol)
        assertEquals(9.0, item.fee, 0.0)
    }

    @Test
    fun `用 Tab 分隔時照常解析`() {
        val rows = parse(
            "type\tsymbol\tname\tprice\tshares\tdate\tfee\n" +
                "BUY\t0050\t元大台灣50\t100\t1000\t2026-03-05\t20"
        )

        assertEquals(20.0, (rows.single() as ImportedRow.Valid).item.fee, 0.0)
    }

    @Test
    fun `用全形逗號分隔時照常解析`() {
        val rows = parse(
            "type，symbol，name，price，shares，date，fee\n" +
                "BUY，0050，元大台灣50，100，1000，2026-03-05，20"
        )

        assertEquals(1_000, (rows.single() as ImportedRow.Valid).item.shares)
    }

    @Test
    fun `完全沒有分隔符號的行 錯誤原因說明找不到逗號`() {
        val row = parse("type,symbol,name,price,shares,date\nBUY 0050 元大台灣50 100 1000 2026-03-05").single()

        assertTrue((row as ImportedRow.Invalid).reason.contains("找不到半形逗號"))
    }

    @Test
    fun `數字的千分位逗號照常接受`() {
        val row = parse("type,symbol,name,price,shares,date,fee\nBUY,2330,台積電,\"1,050\",\"1,000\",2026-03-05,\"1,496\"").single()

        val item = (row as ImportedRow.Valid).item
        assertEquals(1_050.0, item.price, 0.0)
        assertEquals(1_000, item.shares)
        assertEquals(1_496.0, item.fee, 0.0)
    }

    @Test
    fun `沒有標題列時第一行也當成資料`() {
        val rows = parse("BUY,0050,元大台灣50,100,1000,2026-03-05,0,,,,,")

        assertEquals(1, rows.size)
        assertEquals(1, rows.single().lineNumber)
        assertTrue(rows.single() is ImportedRow.Valid)
    }

    @Test
    fun `AI 包在程式碼區塊裡也能解析 行號照原檔`() {
        val rows = parse(resource("same-day.csv"))

        assertEquals(listOf(3, 4), rows.map { it.lineNumber })
        assertTrue(rows.all { it is ImportedRow.Valid })
    }

    @Test
    fun `本 App 匯出的 14 欄格式可以讀 帳戶欄位忽略`() {
        val text = "ID,AccountId,Type,Symbol,Name,Price,Shares,Date,Fee,Tax,Note,Dividend,Total,ParticipatingShares\n" +
            "12,5,BUY,0050,元大台灣50,100.0,1000,2026-03-05,20.0,0.0,,0.0,100020.0,0"

        val item = (parse(text).single() as ImportedRow.Valid).item

        assertEquals(TransactionType.BUY, item.type)
        assertEquals(0L, item.id)
        assertEquals(100_020.0, item.total, 0.0)
        assertEquals(20.0, item.fee, 0.0)
    }

    @Test
    fun `減資的股數正負都接受 一律當成減少`() {
        val item = (parse("type,symbol,name,price,shares,date,fee,tax,note,dividend,total\nCAPITAL_REDUCTION,2002,中鋼,,100,2026-09-01,,,,,500").single() as ImportedRow.Valid).item

        assertEquals(-100, item.shares)
        assertEquals(500.0, item.total, 0.0)
    }

    @Test
    fun `出金的總金額存成正數`() {
        val item = (parse("type,symbol,name,price,shares,date,fee,tax,note,dividend,total\n出金,,,,,2026-02-01,,,,,20000").single() as ImportedRow.Valid).item

        assertEquals(TransactionType.WITHDRAW, item.type)
        assertEquals(20_000.0, item.total, 0.0)
    }

    @Test
    fun `價格是負數或不是數字時是錯誤`() {
        val rows = parse(
            "type,symbol,name,price,shares,date\n" +
                "BUY,0050,元大台灣50,-1,1000,2026-03-05\n" +
                "BUY,0050,元大台灣50,abc,1000,2026-03-05"
        )

        assertTrue(rows.all { it is ImportedRow.Invalid })
    }

    @Test
    fun `台股代號帶上市上櫃後綴時存成純代號`() {
        val rows = parse(
            "type,symbol,name,price,shares,date\n" +
                "BUY,0050.TW,元大台灣50,150,1000,2026-03-05\n" +
                "BUY,6488.TWO,環球晶,500,10,2026-03-05\n" +
                "BUY,AAPL,Apple,200,1,2026-03-05"
        )

        val symbols = rows.map { (it as ImportedRow.Valid).item.symbol }
        assertEquals(listOf("0050", "6488", "AAPL"), symbols)
    }

    @Test
    fun `純數字代號不到 4 碼時標成錯誤列提示掉了前導零`() {
        val rows = parse("type,symbol,name,price,shares,date\nBUY,50,元大台灣50,150,1000,2026-03-05")

        val row = rows.single()
        assertTrue(row is ImportedRow.Invalid)
        assertTrue((row as ImportedRow.Invalid).reason.contains("前導零"))
    }

    @Test
    fun `台股沒填 total 時算到元 美股維持小數`() {
        val rows = parse(
            "type,symbol,name,price,shares,date,fee,tax\n" +
                "BUY,00685L,群益臺灣加權正2,7.8,382,2026-12-31,1,\n" +
                "SELL,00685L,群益臺灣加權正2,8.27,382,2026-12-31,1,3\n" +
                "BUY,AAPL,Apple,123.45,3,2026-12-31,1.5,"
        ).map { (it as ImportedRow.Valid).item.total }

        assertEquals(listOf(2_980.0, 3_155.0, 371.85), rows.map { Math.round(it * 100) / 100.0 })
    }
}
