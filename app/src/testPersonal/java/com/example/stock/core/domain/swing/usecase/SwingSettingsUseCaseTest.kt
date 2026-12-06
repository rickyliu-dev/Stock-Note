package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.fake.FakeSwingAccountSource
import com.example.stock.core.domain.swing.fake.FakeSwingRepository
import com.example.stock.core.domain.swing.fake.SwingTestData
import com.example.stock.core.domain.swing.model.SwingAccount
import com.example.stock.core.domain.swing.model.SwingAllocationBucket
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingSettings
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class SwingSettingsUseCaseTest {

    private val repository = FakeSwingRepository()
    private val source = FakeSwingAccountSource()
    private val updateSettings = UpdateSwingSettingsUseCase(repository, source)
    private val updateBuckets = UpdateSwingAllocationBucketsUseCase(repository)

    @Before
    fun setUp() {
        source.accounts.value = listOf(
            SwingTestData.swingAccount,
            SwingAccount(3L, "美股", "USD", cashManagementEnabled = true),
            SwingAccount(4L, "沒開現金", "TWD", cashManagementEnabled = false)
        )
    }

    @Test
    fun `選新台幣有開現金管理的帳戶並改比例`() = runTest {
        updateSettings(SwingSettings(swingAccountId = SwingTestData.SWING_ID, profitShareBp = 6_000L, cashCapBp = 10_000L))

        assertEquals(SwingSettings(SwingTestData.SWING_ID, 6_000L, 10_000L), repository.settings.value)
    }

    @Test
    fun `非新台幣 沒開現金管理 找不到的帳戶不能當波段帳戶`() {
        listOf(3L, 4L, 99L).forEach { id ->
            assertThrows(SwingInputException::class.java) { runBlocking { updateSettings(SwingSettings(swingAccountId = id)) } }
        }
        assertEquals(SwingSettings(), repository.settings.value)
    }

    @Test
    fun `比例超出 0 到百分之百時拒絕`() {
        assertThrows(SwingInputException::class.java) { runBlocking { updateSettings(SwingSettings(profitShareBp = 10_001L)) } }
        assertThrows(SwingInputException::class.java) { runBlocking { updateSettings(SwingSettings(cashCapBp = -1L)) } }
    }

    @Test
    fun `儲存分配項目時依清單順序重新編排序並去掉名稱前後空白`() = runTest {
        updateBuckets(
            listOf(
                SwingAllocationBucket(name = " 自由使用 ", ratioBp = 4_000L, sortOrder = 9),
                SwingAllocationBucket(name = "現金", ratioBp = 6_000L, sortOrder = 0)
            )
        )

        assertEquals(listOf("自由使用" to 0, "現金" to 1), repository.buckets.value.map { it.name to it.sortOrder })
    }

    @Test
    fun `分配比例合計不是百分之百時不儲存`() {
        assertThrows(SwingInputException::class.java) {
            runBlocking { updateBuckets(listOf(SwingAllocationBucket(name = "現金", ratioBp = 9_000L, sortOrder = 0))) }
        }
        assertEquals(SwingAllocationBucket.DEFAULTS, repository.buckets.value)
    }
}
