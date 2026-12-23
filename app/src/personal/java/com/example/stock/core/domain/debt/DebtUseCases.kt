package com.example.stock.core.domain.debt

import com.example.stock.core.domain.totalasset.RecordTotalAssetSnapshotUseCase
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first

/** 新增或修改一筆負債；存完重存今天的整體資產，讓淨值馬上反映（2026-12-18）。質押改公司名稱時算法跟著走（2026-12-23） */
class SaveDebtRecordUseCase @Inject constructor(
    private val repository: DebtRepository,
    private val pledgeCompanySettings: PledgeCompanySettings,
    private val recordTotalAsset: RecordTotalAssetSnapshotUseCase
) {
    suspend operator fun invoke(record: DebtRecord): Long {
        val normalized = DebtValidator.normalize(record)
        val before = repository.observeAll().first()
        val id = repository.save(normalized)
        ignoringFailure { pledgeCompanySettings.onRecordSaved(before, normalized.copy(id = id)) }
        ignoringFailure { recordTotalAsset() }
        return id
    }
}

/** 刪除一筆負債；之前存的每日整體資產不動，只重存今天 */
class DeleteDebtRecordUseCase @Inject constructor(
    private val repository: DebtRepository,
    private val pledgeCompanySettings: PledgeCompanySettings,
    private val recordTotalAsset: RecordTotalAssetSnapshotUseCase
) {
    suspend operator fun invoke(id: Long) {
        val before = repository.observeAll().first()
        repository.delete(id)
        ignoringFailure { pledgeCompanySettings.onRecordDeleted(before, id) }
        ignoringFailure { recordTotalAsset() }
    }
}

/** 負債已經存好了，後面的整理（公司算法、重存今天的整體資產）失敗不影響存檔 */
private suspend fun ignoringFailure(step: suspend () -> Unit) {
    try {
        step()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // domain 不能用 android.util.Log；這裡吞掉，下次打開整體資產頁或首頁更新報價時會再存
    }
}
