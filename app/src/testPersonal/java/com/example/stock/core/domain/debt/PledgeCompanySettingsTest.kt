package com.example.stock.core.domain.debt

import com.example.stock.core.domain.alert.HedgeAlertZone
import com.example.stock.core.domain.alert.MaintenanceAlertPreferences
import com.example.stock.core.domain.alert.MaintenanceAlertSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 質押公司改名、刪除、換算法時，設定和通知狀態怎麼跟著走（2026-12-23） */
class PledgeCompanySettingsTest {

    private class FakePledgePreferences(vararg separate: String) : PledgeAlertPreferences {
        val separate = MutableStateFlow(separate.toSet())
        override val thresholdsFlow: Flow<PledgeAlertThresholds> = flowOf(PledgeAlertThresholds.DEFAULT)
        override suspend fun setThresholds(thresholds: PledgeAlertThresholds) = Unit
        override val separateCompaniesFlow: Flow<Set<String>> = this.separate
        override suspend fun setRatioMode(companyKey: String, mode: PledgeRatioMode) {
            separate.value = if (mode == PledgeRatioMode.SEPARATE) separate.value + companyKey else separate.value - companyKey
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

    private class FakeRepository(private val records: List<DebtRecord>) : DebtRepository {
        override fun observeAll(): Flow<List<DebtRecord>> = flowOf(records)
        override suspend fun save(record: DebtRecord): Long = record.id
        override suspend fun delete(id: Long) = Unit
    }

    private fun pledge(id: Long, name: String) =
        DebtRecord(id, DebtType.PLEDGE, name, 100_000, 30_000, LocalDate(2026, 1, 1))

    private val alerts = FakeAlertPreferences()

    private fun settings(prefs: FakePledgePreferences, records: List<DebtRecord> = emptyList()) =
        PledgeCompanySettings(FakeRepository(records), prefs, alerts)

    @Test
    fun setMode_clearsLevelsOfThatCompanyOnly() = runTest {
        val prefs = FakePledgePreferences()
        val records = listOf(pledge(1, "甲證金"), pledge(2, "乙證金"), pledge(3, "甲 證金"))
        settings(prefs, records).setMode("甲證金", PledgeRatioMode.SEPARATE)
        assertEquals(setOf("甲證金"), prefs.separate.value)
        assertEquals(setOf(1L, 3L), alerts.cleared)
    }

    @Test
    fun renameLastRecord_movesMode() = runTest {
        val prefs = FakePledgePreferences("甲證金")
        settings(prefs).onRecordSaved(listOf(pledge(1, "甲證金")), pledge(1, "甲證金公司"))
        assertEquals(setOf("甲證金公司"), prefs.separate.value)
        assertEquals(setOf(1L), alerts.cleared)
    }

    @Test
    fun renameOneOfMany_keepsOldMode_andNewCompanyInheritsIt() = runTest {
        val prefs = FakePledgePreferences("甲證金")
        settings(prefs).onRecordSaved(listOf(pledge(1, "甲證金"), pledge(2, "甲證金")), pledge(1, "丙證金"))
        assertEquals(setOf("甲證金", "丙證金"), prefs.separate.value)
    }

    @Test
    fun renameIntoExistingCompany_followsThatCompany() = runTest {
        val before = listOf(pledge(1, "甲證金"), pledge(2, "乙證金"))
        val separateMoved = FakePledgePreferences("甲證金")
        settings(separateMoved).onRecordSaved(before, pledge(1, "乙證金"))
        assertEquals(emptySet<String>(), separateMoved.separate.value)

        val separateTarget = FakePledgePreferences("乙證金")
        settings(separateTarget).onRecordSaved(before, pledge(1, "乙證金"))
        assertEquals(setOf("乙證金"), separateTarget.separate.value)
    }

    @Test
    fun sameCompanyOrNewRecord_changesNothing() = runTest {
        val prefs = FakePledgePreferences("甲證金")
        settings(prefs).onRecordSaved(listOf(pledge(1, "甲證金")), pledge(1, "甲 證金"))
        settings(prefs).onRecordSaved(listOf(pledge(1, "甲證金")), pledge(2, "乙證金"))
        assertEquals(setOf("甲證金"), prefs.separate.value)
        assertEquals(emptySet<Long>(), alerts.cleared)
    }

    @Test
    fun delete_removesModeOnlyWithLastRecord() = runTest {
        val prefs = FakePledgePreferences("甲證金")
        settings(prefs).onRecordDeleted(listOf(pledge(1, "甲證金"), pledge(2, "甲證金")), 1)
        assertEquals(setOf("甲證金"), prefs.separate.value)
        settings(prefs).onRecordDeleted(listOf(pledge(2, "甲證金")), 2)
        assertEquals(emptySet<String>(), prefs.separate.value)
    }
}
