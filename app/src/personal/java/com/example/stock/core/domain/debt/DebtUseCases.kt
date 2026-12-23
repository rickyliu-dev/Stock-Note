package com.example.stock.core.domain.debt

import com.example.stock.core.domain.alert.MaintenanceAlertPreferences
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.totalasset.RecordTotalAssetSnapshotUseCase
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first

/**
 * 新增或修改一筆負債；存完重存今天的整體資產，讓淨值馬上反映（2026-12-18）。
 * 質押的名稱就是公司名稱；改到別家公司時清掉那筆上一次的通知狀態，之後照新的公司重新看（2026-12-23）。
 */
class SaveDebtRecordUseCase @Inject constructor(
    private val repository: DebtRepository,
    private val companyRepository: PledgeCompanyRepository,
    private val alertPreferences: MaintenanceAlertPreferences,
    private val recordTotalAsset: RecordTotalAssetSnapshotUseCase
) {
    suspend operator fun invoke(record: DebtRecord): Long {
        val normalized = withCompanyName(DebtValidator.normalize(record))
        val before = repository.observeAll().first().firstOrNull { it.id == normalized.id }
        val id = repository.save(normalized)
        if (before != null && before.pledgeCompanyId != normalized.pledgeCompanyId) {
            ignoringFailure { alertPreferences.clearPledgeLevels(setOf(id)) }
        }
        ignoringFailure { recordTotalAsset() }
        return id
    }

    private suspend fun withCompanyName(record: DebtRecord): DebtRecord {
        val companyId = record.pledgeCompanyId ?: return record
        val company = companyRepository.observeAll().first().firstOrNull { it.id == companyId }
            ?: throw HedgeInputException("找不到這家質押公司，請重新選")
        return record.copy(name = company.name)
    }
}

/** 刪除一筆負債；之前存的每日整體資產不動，只重存今天。質押公司會留著 */
class DeleteDebtRecordUseCase @Inject constructor(
    private val repository: DebtRepository,
    private val recordTotalAsset: RecordTotalAssetSnapshotUseCase
) {
    suspend operator fun invoke(id: Long) {
        repository.delete(id)
        ignoringFailure { recordTotalAsset() }
    }
}

/** 資料已經存好了，後面的整理（清通知狀態、重存今天的整體資產）失敗不影響存檔 */
internal suspend fun ignoringFailure(step: suspend () -> Unit) {
    try {
        step()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // domain 不能用 android.util.Log；這裡吞掉，下次打開整體資產頁或首頁更新報價時會再存
    }
}
