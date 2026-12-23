package com.example.stock.core.domain.debt

import com.example.stock.core.domain.alert.HedgeAlertZone
import com.example.stock.core.domain.alert.MaintenanceAlertPreferences
import com.example.stock.core.domain.alert.MaintenanceAlertSettings
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.totalasset.RecordTotalAssetSnapshotUseCase
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** 質押公司新增、修改、刪除，和質押換公司（2026-12-23）；數字都是編的 */
class PledgeCompanyUseCasesTest {

    private class FakeDebts(vararg initial: DebtRecord) : DebtRepository {
        val records = MutableStateFlow(initial.toList())
        override fun observeAll(): Flow<List<DebtRecord>> = records
        override suspend fun save(record: DebtRecord): Long {
            val id = if (record.id == 0L) (records.value.maxOfOrNull { it.id } ?: 0L) + 1 else record.id
            records.value = records.value.filterNot { it.id == id } + record.copy(id = id)
            return id
        }
        override suspend fun delete(id: Long) {
            records.value = records.value.filterNot { it.id == id }
        }
    }

    private class FakeCompanies(private val debts: FakeDebts, vararg initial: PledgeCompany) : PledgeCompanyRepository {
        val companies = MutableStateFlow(initial.toList())
        override fun observeAll(): Flow<List<PledgeCompany>> = companies
        override suspend fun save(company: PledgeCompany): Long {
            val id = if (company.id == 0L) (companies.value.maxOfOrNull { it.id } ?: 0L) + 1 else company.id
            companies.value = (companies.value.filterNot { it.id == id } + company.copy(id = id)).sortedBy { it.id }
            return id
        }
        override suspend fun deleteIfEmpty(id: Long): Boolean {
            if (debts.records.value.any { it.pledgeCompanyId == id }) return false
            companies.value = companies.value.filterNot { it.id == id }
            return true
        }
    }

    private class FakeAlertPreferences : MaintenanceAlertPreferences {
        var cleared: Set<Long> = emptySet()
        override val settingsFlow: Flow<MaintenanceAlertSettings> = flowOf(MaintenanceAlertSettings())
        override suspend fun setHedgeEnabled(enabled: Boolean) = Unit
        override suspend fun lastHedgeZone(): HedgeAlertZone? = null
        override suspend fun setLastHedgeZone(zone: HedgeAlertZone?) = Unit
        override suspend fun setPledgeEnabled(enabled: Boolean) = Unit
        override suspend fun lastPledgeLevels(): Map<Long, PledgeAlertLevel> = emptyMap()
        override suspend fun setLastPledgeLevels(levels: Map<Long, PledgeAlertLevel>) = Unit
        override suspend fun clearPledgeLevels(debtIds: Set<Long>) {
            cleared = cleared + debtIds
        }
    }

    private fun pledge(id: Long, companyId: Long, ratePpm: Long = 30_000) = DebtRecord(
        id = id,
        type = DebtType.PLEDGE,
        name = "",
        principal = 100_000,
        annualRatePpm = ratePpm,
        startDate = LocalDate(2026, 1, 1),
        pledgeCompanyId = companyId
    )

    private val debts = FakeDebts(pledge(1, companyId = 1), pledge(2, companyId = 2), pledge(3, companyId = 1))
    private val companies = FakeCompanies(debts, PledgeCompany(1, "甲證金"), PledgeCompany(2, "乙證金"), PledgeCompany(3, "空的"))
    private val alerts = FakeAlertPreferences()
    private val saveCompany = SavePledgeCompanyUseCase(companies, debts, alerts)
    private val deleteCompany = DeletePledgeCompanyUseCase(companies)

    // 重存整體資產這裡不測；mock 沒設定會丟例外，存檔也不能因此失敗
    private val saveDebt = SaveDebtRecordUseCase(debts, companies, alerts, mockk<RecordTotalAssetSnapshotUseCase>())

    private suspend fun assertRejected(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: HedgeInputException) {
            return
        }
        fail("應該要擋下來")
    }

    @Test
    fun saveCompany_trimsName_rejectsBlankDuplicateAndBadRate() = runTest {
        val saved = saveCompany(PledgeCompany(name = " 丁證金 ", defaultRatePpm = 25_000))
        assertEquals(PledgeCompany(4, "丁證金", PledgeRatioMode.COMBINED, 25_000), saved)
        assertRejected { saveCompany(PledgeCompany(name = "  ")) }
        assertRejected { saveCompany(PledgeCompany(name = "甲 證金")) }
        assertRejected { saveCompany(PledgeCompany(id = 2, name = "甲證金")) }
        assertRejected { saveCompany(PledgeCompany(name = "戊", defaultRatePpm = 1_000_001)) }
        // 自己改空白不算重複
        assertEquals("甲 證金", saveCompany(PledgeCompany(id = 1, name = "甲 證金")).name)
        assertEquals(4, companies.companies.value.size)
    }

    @Test
    fun changeMode_clearsLevelsOfThatCompanyOnly() = runTest {
        saveCompany(PledgeCompany(1, "甲證金", PledgeRatioMode.SEPARATE))
        assertEquals(setOf(1L, 3L), alerts.cleared)
    }

    @Test
    fun changeNameOrDefaultRate_leavesPledgesAndLevelsAlone() = runTest {
        val before = debts.records.value
        saveCompany(PledgeCompany(1, "甲證金公司", defaultRatePpm = 45_000))
        assertEquals(before, debts.records.value)
        assertTrue(alerts.cleared.isEmpty())
    }

    @Test
    fun deleteCompany_onlyWhenEmpty() = runTest {
        assertRejected { deleteCompany(1) }
        assertEquals(3, debts.records.value.size)
        assertEquals(3, companies.companies.value.size)
        deleteCompany(3)
        assertEquals(listOf(1L, 2L), companies.companies.value.map { it.id })
    }

    @Test
    fun savePledge_takesCompanyName_andUnknownCompanyRejected() = runTest {
        val id = saveDebt(pledge(0, companyId = 2))
        assertEquals("乙證金", debts.records.value.single { it.id == id }.name)
        assertTrue(alerts.cleared.isEmpty())
        assertRejected { saveDebt(pledge(0, companyId = 99)) }
        assertEquals(4, debts.records.value.size)
    }

    @Test
    fun movePledgeToAnotherCompany_clearsItsLevel_editingInPlaceDoesNot() = runTest {
        saveDebt(pledge(1, companyId = 1, ratePpm = 20_000))
        assertTrue(alerts.cleared.isEmpty())
        saveDebt(pledge(1, companyId = 2))
        assertEquals(setOf(1L), alerts.cleared)
    }
}
