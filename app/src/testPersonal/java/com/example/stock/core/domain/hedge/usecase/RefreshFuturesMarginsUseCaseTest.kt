package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.fake.FakeFuturesContractSpecRepository
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.TaifexMarginTable
import com.example.stock.core.domain.hedge.repository.FuturesMarginFetcher
import java.io.IOException
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 卡 30：從期交所保證金一覽表更新契約設定的原始保證金 */
class RefreshFuturesMarginsUseCaseTest {

    private val specs = FakeFuturesContractSpecRepository()

    private fun sample(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("taifex/$name")).readBytes().toString(Charsets.UTF_8)

    private class FakeFetcher(val responses: MutableMap<TaifexMarginTable, () -> String>) : FuturesMarginFetcher {
        val calls = mutableListOf<TaifexMarginTable>()
        override suspend fun fetch(table: TaifexMarginTable): String {
            calls += table
            return responses.getValue(table)()
        }
    }

    private val fetcher = FakeFetcher(
        mutableMapOf(
            TaifexMarginTable.STOCK_FUTURES_ETF to { sample("margin_ssf_etf.json") },
            TaifexMarginTable.INDEX_FUTURES to { sample("margin_index.json") }
        )
    )
    private val refresh = RefreshFuturesMarginsUseCase(specs, fetcher)

    /** 預設四個契約都設定期交所代碼（和資料庫寫入的預設值相同） */
    private fun useDefaultQuoteCodes(margin: Long = 0L) {
        specs.specs.value = FuturesContractSpec.DEFAULTS.map { it.copy(quoteCode = it.code, originalMarginPerLot = margin) }
    }

    private fun spec(code: String) = specs.specs.value.first { it.code == code }

    @Test
    fun `數字不同才更新並記公告日期 四個預設契約都找得到`() = runTest {
        useDefaultQuoteCodes()

        val result = refresh()

        assertEquals(8_700L, spec("SRF").originalMarginPerLot)
        assertEquals(701_000L, spec("TX").originalMarginPerLot)
        assertEquals(175_250L, spec("MTX").originalMarginPerLot)
        assertEquals(35_050L, spec("TMF").originalMarginPerLot)
        assertEquals(LocalDate(2026, 11, 20), spec("SRF").marginDate)
        assertEquals(4, result.changes.size)
        assertEquals(0L, result.changes.first { it.contractCode == "SRF" }.before)
        assertTrue(result.failed.isEmpty())
        assertNull(result.error)
    }

    @Test
    fun `數字相同不寫也不提示`() = runTest {
        useDefaultQuoteCodes()
        specs.specs.value = specs.specs.value.map { if (it.code == "SRF") it.copy(originalMarginPerLot = 8_700L) else it }

        val result = refresh()

        assertTrue(result.changes.none { it.contractCode == "SRF" })
        assertNull(spec("SRF").marginDate)
    }

    @Test
    fun `自動更新關掉的契約與沒有期交所代碼的契約不動`() = runTest {
        useDefaultQuoteCodes(margin = 9_999L)
        specs.specs.value = specs.specs.value.map {
            when (it.code) {
                "SRF" -> it.copy(marginAutoUpdate = false)
                "TX" -> it.copy(quoteCode = null)
                else -> it
            }
        }

        refresh()

        assertEquals(9_999L, spec("SRF").originalMarginPerLot)
        assertEquals(9_999L, spec("TX").originalMarginPerLot)
        assertEquals(175_250L, spec("MTX").originalMarginPerLot)
    }

    @Test
    fun `指數期貨的表抓不到時 舊值不動並回傳原因 股票期貨照常更新`() = runTest {
        useDefaultQuoteCodes(margin = 1_000L)
        fetcher.responses[TaifexMarginTable.INDEX_FUTURES] = { throw IOException("HTTP 503") }

        val result = refresh()

        assertEquals(8_700L, spec("SRF").originalMarginPerLot)
        assertEquals(1_000L, spec("TX").originalMarginPerLot)
        assertEquals(listOf("TMF", "MTX", "TX").sorted(), result.failed.sorted())
        assertNotNull(result.error)
    }

    @Test
    fun `期貨價格 1 小時內已更新過時不送請求`() = runTest {
        useDefaultQuoteCodes()

        val result = refresh(skip = true)

        assertTrue(result.skipped)
        assertTrue(fetcher.calls.isEmpty())
    }

    @Test
    fun `只有股票期貨時不抓指數期貨的表`() = runTest {
        specs.specs.value = listOf(FuturesContractSpec("SRF", "小型 0050 期貨", 1_000L, quoteCode = "SRF"))

        refresh()

        assertTrue(TaifexMarginTable.INDEX_FUTURES !in fetcher.calls)
    }

    @Test
    fun `手動改了原始保證金就標成手動 沒改數字時保留公告日期`() = runTest {
        useDefaultQuoteCodes()
        refresh()
        val update = UpdateFuturesContractSpecUseCase(specs)

        update(spec("SRF").copy(marginAutoUpdate = false))
        assertEquals(LocalDate(2026, 11, 20), spec("SRF").marginDate)

        update(spec("SRF").copy(originalMarginPerLot = 9_200L))
        assertNull(spec("SRF").marginDate)
        assertEquals(false, spec("SRF").marginAutoUpdate)
    }
}
