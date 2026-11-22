package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.FuturesQuote
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 卡 3-6：futures_quote 表（HedgeDatabase v6）的轉換 */
class FuturesQuoteRepositoryImplTest {

    private val dao = mockk<FuturesQuoteDao>(relaxed = true)
    private val repo = FuturesQuoteRepositoryImpl(dao)
    private val time = Instant.fromEpochMilliseconds(1_795_200_000_000L)

    private val entity = FuturesQuoteEntity(
        contractCode = "SRF",
        contractMonth = "202612",
        priceTimes100 = 8_440L,
        isSettlement = true,
        tradingDate = "2026-11-20",
        fetchedAt = time.toEpochMilliseconds()
    )
    private val quote = FuturesQuote(
        contractCode = "SRF",
        contractMonth = "202612",
        priceTimes100 = 8_440L,
        isSettlement = true,
        tradingDate = LocalDate(2026, 11, 20),
        fetchedAt = time
    )

    @Test
    fun `讀取時日期字串轉成 LocalDate`() = runTest {
        every { dao.observeAll() } returns flowOf(listOf(entity))

        assertEquals(listOf(quote), repo.observeAll().first())
    }

    @Test
    fun `儲存時所有欄位原樣傳給 DAO`() = runTest {
        repo.saveAll(listOf(quote))

        coVerify(exactly = 1) { dao.upsertAll(listOf(entity)) }
    }
}
