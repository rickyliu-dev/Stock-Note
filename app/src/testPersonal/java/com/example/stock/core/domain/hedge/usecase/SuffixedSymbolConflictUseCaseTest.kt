package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.HedgeSymbolConfig
import com.example.stock.core.domain.hedge.fake.FakeHedgeSymbolConfigRepository
import com.example.stock.core.domain.hedge.fake.FakeSpotHoldingsSource
import com.example.stock.core.domain.hedge.model.SpotAccount
import com.example.stock.core.domain.hedge.model.SuffixedSymbolConflict
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SuffixedSymbolConflictUseCaseTest {

    private val spot = FakeSpotHoldingsSource()
    private val configs = FakeHedgeSymbolConfigRepository()
    private val observeConflicts = ObserveSuffixedSymbolConflictsUseCase(spot, configs)
    private val resolveConflict = ResolveSuffixedSymbolConflictUseCase(configs)

    private fun config(accountId: Long, symbol: String, include: Boolean, weightTimes100: Long) =
        HedgeSymbolConfig(accountId, symbol, include, weightTimes100)

    @Before
    fun setUp() {
        spot.accounts.value = listOf(SpotAccount(1L, "長期"), SpotAccount(2L, "波段"))
    }

    @Test
    fun `沒有帶後綴的設定時沒有衝突`() = runTest {
        configs.configs.value = listOf(
            config(1L, "0050", include = true, weightTimes100 = 100),
            config(1L, "AAPL", include = false, weightTimes100 = 100),
            config(1L, "BTC-USD", include = false, weightTimes100 = 100)
        )

        assertEquals(emptyList<SuffixedSymbolConflict>(), observeConflicts().first())
    }

    @Test
    fun `同帳戶 TW 與 TWO 並存時列成一筆衝突，選項依代號排序`() = runTest {
        val tw = config(1L, "1234.TW", include = true, weightTimes100 = 100)
        val two = config(1L, "1234.TWO", include = false, weightTimes100 = 50)
        configs.configs.value = listOf(two, config(1L, "0050", include = true, weightTimes100 = 100), tw)

        assertEquals(
            listOf(SuffixedSymbolConflict(1L, "長期", "1234", listOf(tw, two))),
            observeConflicts().first()
        )
    }

    @Test
    fun `之後又設定了純代號時，純代號那筆也列為選項`() = runTest {
        val plain = config(1L, "1234", include = true, weightTimes100 = 200)
        val tw = config(1L, "1234.TW", include = false, weightTimes100 = 100)
        val two = config(1L, "1234.TWO", include = false, weightTimes100 = 50)
        configs.configs.value = listOf(tw, two, plain)

        assertEquals(listOf(plain, tw, two), observeConflicts().first().single().options)
    }

    @Test
    fun `依帳戶清單順序列出，已刪除帳戶的設定不列`() = runTest {
        configs.configs.value = listOf(
            config(2L, "5678.TW", include = true, weightTimes100 = 100),
            config(2L, "5678.TWO", include = true, weightTimes100 = 100),
            config(1L, "1234.TW", include = true, weightTimes100 = 100),
            config(1L, "1234.TWO", include = true, weightTimes100 = 100),
            config(9L, "9999.TW", include = true, weightTimes100 = 100),
            config(9L, "9999.TWO", include = true, weightTimes100 = 100)
        )

        assertEquals(
            listOf(1L to "1234", 2L to "5678"),
            observeConflicts().first().map { it.accountId to it.code }
        )
    }

    @Test
    fun `選好保留的那筆後存成純代號，帶後綴的都刪掉，其他設定不動`() = runTest {
        val tw = config(1L, "1234.TW", include = false, weightTimes100 = 100)
        val two = config(1L, "1234.TWO", include = true, weightTimes100 = 50)
        val other = config(1L, "0050", include = true, weightTimes100 = 100)
        val otherAccount = config(2L, "1234.TW", include = true, weightTimes100 = 100)
        configs.configs.value = listOf(tw, two, other, otherAccount)
        val conflict = observeConflicts().first().first { it.accountId == 1L }

        resolveConflict(conflict, keep = two)

        assertEquals(
            listOf(other, config(1L, "1234", include = true, weightTimes100 = 50), otherAccount)
                .sortedWith(compareBy({ it.accountId }, { it.symbol })),
            configs.configs.value.sortedWith(compareBy({ it.accountId }, { it.symbol }))
        )
        assertEquals(listOf(2L), observeConflicts().first().map { it.accountId })
    }

    @Test
    fun `保留的設定不在選項裡時丟例外`() = runTest {
        val tw = config(1L, "1234.TW", include = false, weightTimes100 = 100)
        val two = config(1L, "1234.TWO", include = true, weightTimes100 = 50)
        configs.configs.value = listOf(tw, two)
        val conflict = observeConflicts().first().single()

        val error = runCatching { resolveConflict(conflict, keep = config(1L, "0050", true, 100)) }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertEquals(listOf(tw, two), configs.configs.value)
    }
}
