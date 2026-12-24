package com.example.stock.core.domain.totalasset

import com.example.stock.core.domain.hedge.fake.FakeHedgeClock
import com.example.stock.core.domain.hedge.model.HedgeInputException
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** 其他資產的新增、修改、刪除（2026-12-24） */
class OtherAssetUseCasesTest {

    private fun day(d: Int) = LocalDate(2026, 12, d)
    private val repository = FakeOtherAssetRepository()

    private fun save(today: Int) = SaveOtherAssetUseCase(repository, FakeHedgeClock(day(today)))
    private fun delete(today: Int) = DeleteOtherAssetUseCase(repository, FakeHedgeClock(day(today)))

    private suspend fun assertRejected(message: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: HedgeInputException) {
            assertEquals(message, e.reason)
            return
        }
        fail("應該要擋下來：$message")
    }

    @Test
    fun `新增後每天沿用，從選的那天開始算`() = runTest {
        save(24)(null, " 生活費 ", 50_000L, day(18), false)

        val asset = repository.items.single()
        assertEquals("生活費", asset.name)
        assertEquals(day(24), asset.createdOn)
        assertEquals(listOf(0L, 50_000L, 50_000L, 50_000L), listOf(17, 18, 24, 31).map { asset.amountOn(day(it)) })
    }

    @Test
    fun `之後改金額從那天起算，以前不變`() = runTest {
        save(24)(null, "加密貨幣", 80_000L, day(18), false)
        save(28)(1L, "加密貨幣", 90_000L, day(18), false)

        assertEquals(listOf(80_000L, 90_000L), listOf(27, 28).map { repository.items.single().amountOn(day(it)) })
    }

    @Test
    fun `新增當天改金額是更正，從開始那天就用新數字`() = runTest {
        save(24)(null, "美股", 60_000L, day(18), false)
        save(24)(1L, "美股", 600_000L, day(18), false)

        assertEquals(listOf(OtherAssetValue(day(18), 600_000L)), repository.items.single().values)
    }

    @Test
    fun `只改名稱不多記一筆金額`() = runTest {
        save(24)(null, "美股", 60_000L, day(18), false)
        save(28)(1L, "美股（複委託）", 60_000L, day(18), false)

        assertEquals("美股（複委託）", repository.items.single().name)
        assertEquals(1, repository.items.single().values.size)
    }

    @Test
    fun `「這是現金」新增時勾，之後可以改，金額不多記一筆`() = runTest {
        save(24)(null, "生活費", 50_000L, day(18), true)
        assertTrue(repository.items.single().isCash)
        save(28)(1L, "生活費", 50_000L, day(18), false)
        assertEquals(listOf(false to 1), repository.items.map { it.isCash to it.values.size })
    }

    @Test
    fun `不合理的輸入會擋`() = runTest {
        save(24)(null, "美股", 60_000L, day(18), false)
        assertRejected("請填名稱") { save(24)(null, "  ", 1L, day(18), false) }
        assertRejected("金額不能是負的") { save(24)(null, "黃金", -1L, day(18), false) }
        assertRejected("開始日不能在今天以後") { save(24)(null, "黃金", 1L, day(25), false) }
        assertRejected("已經有「美股」了") { save(24)(null, "美股", 1L, day(18), false) }
        assertRejected("金額太大，請確認有沒有多打 0") { save(24)(null, "黃金", TotalAssetHistory.MAX_AMOUNT + 1, day(18), false) }
    }

    @Test
    fun `刪除從今天起不算，過去還在，同名可以再加`() = runTest {
        save(24)(null, "美股", 60_000L, day(18), false)
        delete(28)(1L, includePast = false)

        assertEquals(listOf(60_000L, 0L, 0L), listOf(27, 28, 31).map { repository.items.single().amountOn(day(it)) })
        save(28)(null, "美股", 1L, day(28), false)
        assertEquals(2, repository.items.size)
    }

    @Test
    fun `連過去一起刪，或今天才開始算的，整筆拿掉`() = runTest {
        save(24)(null, "美股", 60_000L, day(18), false)
        delete(28)(1L, includePast = true)
        assertTrue(repository.items.isEmpty())

        save(28)(null, "黃金", 1L, day(28), false)
        delete(28)(1L, includePast = false)
        assertTrue(repository.items.isEmpty())
    }
}
