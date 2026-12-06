package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.calc.SwingAllocationCalculator
import com.example.stock.core.domain.swing.model.SwingAllocationBucket
import com.example.stock.core.domain.swing.repository.SwingRepository
import javax.inject.Inject

/** 儲存提領分配項目（卡 41）：依清單順序重新編排序，已結算季度的分配明細不受影響 */
class UpdateSwingAllocationBucketsUseCase @Inject constructor(
    private val repository: SwingRepository
) {

    /** @throws com.example.stock.core.domain.swing.model.SwingInputException 項目不合法、比例合計不是 100% */
    suspend operator fun invoke(buckets: List<SwingAllocationBucket>) {
        SwingAllocationCalculator.validateBuckets(buckets)
        repository.saveBuckets(buckets.mapIndexed { index, bucket -> bucket.copy(name = bucket.name.trim(), sortOrder = index) })
    }
}
