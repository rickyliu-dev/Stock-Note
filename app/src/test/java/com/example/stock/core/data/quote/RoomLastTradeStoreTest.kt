package com.example.stock.core.data.quote

import com.example.stock.core.data.market.LastTradeDao
import com.example.stock.core.data.market.LastTradeEntity
import com.example.stock.core.domain.quote.LastTrade
import com.example.stock.core.domain.quote.LastTradeSource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.math.BigDecimal
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class RoomLastTradeStoreTest {

    private val dao = mockk<LastTradeDao>(relaxed = true)
    private val store = RoomLastTradeStore(dao)
    private val row = LastTradeEntity("2330", "2026-12-01", 228_000L, 1796086850000L, "09:00:10", "LAST")

    @Test
    fun `寫入時價格存 100 倍的整數`() = runTest {
        val trade = LastTrade(
            LocalDate(2026, 12, 1), BigDecimal("2280.0000"), 1796086850000L, "09:00:10", LastTradeSource.LAST
        )

        store.save(mapOf("2330" to trade))

        coVerify { dao.upsertAll(listOf(row)) }
    }

    @Test
    fun `讀回只給要的代號 不認得的來源略過`() = runTest {
        coEvery { dao.findAll() } returns listOf(row, row.copy(symbol = "0050"), row.copy(symbol = "6488", source = "X"))

        val expected = LastTrade(
            LocalDate(2026, 12, 1), BigDecimal("2280.00"), 1796086850000L, "09:00:10", LastTradeSource.LAST
        )
        assertEquals(mapOf("2330" to expected), store.load(listOf("2330", "6488")))
    }
}
