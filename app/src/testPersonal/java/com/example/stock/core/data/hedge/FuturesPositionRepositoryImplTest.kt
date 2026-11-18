package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesSide
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FuturesPositionRepositoryImplTest {

    private val dao = mockk<FuturesPositionDao>(relaxed = true)
    private val repo = FuturesPositionRepositoryImpl(dao)

    private val openEntity = FuturesPositionEntity(
        id = 5L,
        contractCode = "SRF",
        contractMonth = "202612",
        side = "SHORT",
        lots = 2L,
        openDate = "2026-11-02",
        openPriceTimes100 = 10_250L,
        openFeeAndTax = 40L,
        closeDate = null,
        closePriceTimes100 = null,
        closeFeeAndTax = null,
        note = "11 月轉倉來的"
    )

    private val openPosition = FuturesPosition(
        id = 5L,
        contractCode = "SRF",
        contractMonth = "202612",
        side = FuturesSide.SHORT,
        lots = 2L,
        openDate = LocalDate(2026, 11, 2),
        openPriceTimes100 = 10_250L,
        openFeeAndTax = 40L,
        note = "11 月轉倉來的"
    )

    private val closedEntity = openEntity.copy(
        id = 6L,
        side = "LONG",
        closeDate = "2026-11-20",
        closePriceTimes100 = 10_000L,
        closeFeeAndTax = 40L
    )

    private val closedPosition = openPosition.copy(
        id = 6L,
        side = FuturesSide.LONG,
        closeDate = LocalDate(2026, 11, 20),
        closePriceTimes100 = 10_000L,
        closeFeeAndTax = 40L
    )

    @Test
    fun `讀取時把日期字串與方向轉成業務模型 未平倉的出場欄位是 null`() = runTest {
        every { dao.observeAll() } returns flowOf(listOf(openEntity, closedEntity))

        assertEquals(listOf(openPosition, closedPosition), repo.observeAll().first())
    }

    @Test
    fun `新增時所有欄位原樣傳給 DAO 日期存成 ISO 字串`() = runTest {
        coEvery { dao.insert(any()) } returns 5L

        val id = repo.insert(openPosition)

        assertEquals(5L, id)
        coVerify(exactly = 1) { dao.insert(openEntity) }
    }

    @Test
    fun `修改已平倉的部位時出場欄位也寫入`() = runTest {
        repo.update(closedPosition)

        coVerify(exactly = 1) { dao.update(closedEntity) }
    }

    @Test
    fun `部分平倉時兩列一起交給 DAO 的 transaction`() = runTest {
        val remaining = openPosition.copy(id = 0L, lots = 1L, openFeeAndTax = 20L)

        repo.splitClose(closedPosition, remaining)

        coVerify(exactly = 1) {
            dao.splitClose(closedEntity, openEntity.copy(id = 0L, lots = 1L, openFeeAndTax = 20L))
        }
    }

    @Test
    fun `依 id 查不到時回傳 null`() = runTest {
        coEvery { dao.getById(9L) } returns null

        assertNull(repo.getById(9L))
    }

    @Test
    fun `刪除與計數直接呼叫 DAO`() = runTest {
        coEvery { dao.countByContract("SRF") } returns 3

        assertEquals(3, repo.countByContract("SRF"))
        repo.delete(5L)

        coVerify(exactly = 1) { dao.deleteById(5L) }
    }
}
