package com.example.stock.core.domain.debt

import com.example.stock.core.domain.alert.MaintenanceAlertPreferences
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 每家質押公司選的維持率算法（2026-12-23），跟著公司名稱走：
 * - 改算法、或某一筆換公司名稱：清掉那幾筆上一次的通知狀態，下次檢查時已經低於提醒線就重新通知一次。
 * - 改名後是新的一家：沿用原本那家的算法；改成已經有的公司：照那家的。
 * - 一家公司最後一筆被改名或刪掉：那家的算法也刪掉，之後再新增同名的從「整合」開始。
 */
class PledgeCompanySettings @Inject constructor(
    private val repository: DebtRepository,
    private val pledgePreferences: PledgeAlertPreferences,
    private val alertPreferences: MaintenanceAlertPreferences
) {

    suspend fun setMode(companyKey: String, mode: PledgeRatioMode) {
        pledgePreferences.setRatioMode(companyKey, mode)
        val ids = repository.observeAll().first()
            .filter { it.type == DebtType.PLEDGE && PledgeCompany.keyOf(it.name) == companyKey }
            .map { it.id }
        alertPreferences.clearPledgeLevels(ids.toSet())
    }

    /** 修改存檔後：[before] 是存檔前的全部負債，[saved] 是存好的那筆（新增的不用處理） */
    suspend fun onRecordSaved(before: List<DebtRecord>, saved: DebtRecord) {
        val old = before.firstOrNull { it.id == saved.id } ?: return
        if (old.type != DebtType.PLEDGE || saved.type != DebtType.PLEDGE) return
        val oldKey = PledgeCompany.keyOf(old.name)
        val newKey = PledgeCompany.keyOf(saved.name)
        if (oldKey == newKey) return
        val otherKeys = companyKeys(before, exceptId = saved.id)
        val oldIsSeparate = oldKey in pledgePreferences.separateCompaniesFlow.first()
        if (oldIsSeparate && newKey !in otherKeys) pledgePreferences.setRatioMode(newKey, PledgeRatioMode.SEPARATE)
        if (oldIsSeparate && oldKey !in otherKeys) pledgePreferences.setRatioMode(oldKey, PledgeRatioMode.COMBINED)
        alertPreferences.clearPledgeLevels(setOf(saved.id))
    }

    /** 刪除後：[before] 是刪除前的全部負債。通知狀態由下次檢查清掉 */
    suspend fun onRecordDeleted(before: List<DebtRecord>, id: Long) {
        val old = before.firstOrNull { it.id == id && it.type == DebtType.PLEDGE } ?: return
        val key = PledgeCompany.keyOf(old.name)
        if (key !in companyKeys(before, exceptId = id)) pledgePreferences.setRatioMode(key, PledgeRatioMode.COMBINED)
    }

    private fun companyKeys(records: List<DebtRecord>, exceptId: Long): Set<String> = records
        .filter { it.type == DebtType.PLEDGE && it.id != exceptId }
        .map { PledgeCompany.keyOf(it.name) }
        .toSet()
}
