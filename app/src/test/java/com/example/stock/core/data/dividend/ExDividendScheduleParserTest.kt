package com.example.stock.core.data.dividend

import com.example.stock.core.domain.dividend.model.ExDividendEvent
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 證交所除權除息預告表（TWT48U）的解析；欄位用名稱找，日期是民國年 */
class ExDividendScheduleParserTest {

    private val sample = """
        {"stat":"OK","title":"除權除息預告表",
         "fields":["除權除息日期","股票代號","名稱","除權息","無償配股率","現金增資配股率","現金增資認購價","現金股利","詳細資料"],
         "data":[
           ["115年01月21日","0050","元大台灣50","息","","","","0.6","<a href='x'>詳細資料</a>"],
           ["115年01月22日","2330","台積電","權","0.1","","","",""],
           ["115/01/23","0056","元大高股息","息","","","","1,000.00000000",""]
         ]}
    """.trimIndent()

    @Test
    fun `只留有現金股利的 民國年轉西元`() {
        val events = ExDividendScheduleParser.parse(sample)
        assertEquals(2, events.size)
        assertEquals(ExDividendEvent("0050", "元大台灣50", LocalDate(2026, 1, 21), BigDecimal("0.6")), events[0])
        assertEquals(LocalDate(2026, 1, 23), events[1].exDate)
        assertEquals(0, BigDecimal("1000").compareTo(events[1].cashDividend))
    }

    @Test
    fun `沒有資料 不算錯`() {
        assertTrue(ExDividendScheduleParser.parse("""{"stat":"很抱歉，沒有符合條件的資料!"}""").isEmpty())
    }

    @Test
    fun `日期格式`() {
        assertEquals(LocalDate(2026, 12, 18), ExDividendScheduleParser.parseDate("1151218"))
        assertEquals(LocalDate(2026, 12, 18), ExDividendScheduleParser.parseDate("2026-12-18"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `找不到欄位 丟錯`() {
        ExDividendScheduleParser.parse("""{"stat":"OK","fields":["A"],"data":[]}""")
    }

    @Test
    fun `存著的和新抓的合併 同一天用新的 太舊的丟掉`() {
        val today = LocalDate(2026, 12, 15)
        val old = ExDividendEvent("0056", "", LocalDate(2026, 7, 1), BigDecimal.ONE)
        val stored = ExDividendEvent("0050", "", LocalDate(2026, 12, 18), BigDecimal("0.5"))
        val fresh = ExDividendEvent("0050", "元大台灣50", LocalDate(2026, 12, 18), BigDecimal("0.6"))
        val merged = ExDividendScheduleRepositoryImpl.merge(listOf(old, stored), listOf(fresh), today)
        assertEquals(listOf(fresh), merged)
        assertEquals(merged, ExDividendScheduleRepositoryImpl.decode(ExDividendScheduleRepositoryImpl.encode(merged)))
    }
}
