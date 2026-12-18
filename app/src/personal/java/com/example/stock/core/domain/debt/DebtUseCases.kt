package com.example.stock.core.domain.debt

import com.example.stock.core.domain.totalasset.RecordTotalAssetSnapshotUseCase
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/** 新增或修改一筆負債；存完重存今天的整體資產，讓淨值馬上反映（2026-12-18） */
class SaveDebtRecordUseCase @Inject constructor(
    private val repository: DebtRepository,
    private val recordTotalAsset: RecordTotalAssetSnapshotUseCase
) {
    suspend operator fun invoke(record: DebtRecord): Long {
        val id = repository.save(DebtValidator.normalize(record))
        refreshTotalAsset(recordTotalAsset)
        return id
    }
}

/** 刪除一筆負債；之前存的每日整體資產不動，只重存今天 */
class DeleteDebtRecordUseCase @Inject constructor(
    private val repository: DebtRepository,
    private val recordTotalAsset: RecordTotalAssetSnapshotUseCase
) {
    suspend operator fun invoke(id: Long) {
        repository.delete(id)
        refreshTotalAsset(recordTotalAsset)
    }
}

/** 重存今天的整體資產失敗不影響負債存檔 */
private suspend fun refreshTotalAsset(recordTotalAsset: RecordTotalAssetSnapshotUseCase) {
    try {
        recordTotalAsset()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // domain 不能用 android.util.Log；這裡吞掉，下次打開整體資產頁或首頁更新報價時會再存
    }
}
