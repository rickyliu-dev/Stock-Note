package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class FuturesContractSpecRepositoryImplTest {

    private val dao = mockk<FuturesContractSpecDao>(relaxed = true)
    private val repo = FuturesContractSpecRepositoryImpl(dao)

    @Test
    fun `開始觀察前先確保四個預設契約存在`() = runTest {
        every { dao.observeAll() } returns flowOf(emptyList())
        val defaults = slot<List<FuturesContractSpecEntity>>()

        repo.observeAll().first()

        coVerify(exactly = 1) { dao.insertDefaultsIfEmpty(capture(defaults)) }
        assertEquals(
            listOf(
                FuturesContractSpecEntity("SRF", "小型 0050 期貨", multiplier = 1_000L, originalMarginPerLot = 0L, proxySymbol = "0050"),
                FuturesContractSpecEntity("TMF", "微台", multiplier = 10L, originalMarginPerLot = 0L, proxySymbol = null),
                FuturesContractSpecEntity("MTX", "小台", multiplier = 50L, originalMarginPerLot = 0L, proxySymbol = null),
                FuturesContractSpecEntity("TX", "大台", multiplier = 200L, originalMarginPerLot = 0L, proxySymbol = null)
            ),
            defaults.captured
        )
    }

    @Test
    fun `讀取時轉成業務模型`() = runTest {
        every { dao.observeAll() } returns flowOf(
            listOf(FuturesContractSpecEntity("SRF", "小型 0050 期貨", 1_000L, 10_000L, "0050"))
        )

        assertEquals(
            listOf(FuturesContractSpec("SRF", "小型 0050 期貨", 1_000L, 10_000L, "0050")),
            repo.observeAll().first()
        )
    }

    @Test
    fun `修改時所有欄位原樣傳給 DAO`() = runTest {
        repo.upsert(FuturesContractSpec("SRF", "小型 0050 期貨", 1_000L, 12_000L, "0050"))

        coVerify(exactly = 1) {
            dao.upsert(FuturesContractSpecEntity("SRF", "小型 0050 期貨", 1_000L, 12_000L, "0050"))
        }
    }

    @Test
    fun `刪除時以代碼呼叫 DAO`() = runTest {
        repo.delete("TX")

        coVerify(exactly = 1) { dao.delete("TX") }
    }
}
