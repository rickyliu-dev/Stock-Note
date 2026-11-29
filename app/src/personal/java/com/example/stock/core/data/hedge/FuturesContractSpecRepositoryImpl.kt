package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FuturesContractSpecRepositoryImpl @Inject constructor(
    private val dao: FuturesContractSpecDao
) : FuturesContractSpecRepository {

    // 開始觀察前先確保預設契約存在：同時涵蓋「從 v1 升級」與「全新安裝」，
    // 不需要 AutoMigration callback 與 onCreate callback 兩套寫法。
    // 每次啟動 App 只檢查一次：不用每個訂閱都跑一次 transaction，
    // 使用者把契約全部刪掉之後，在這次執行期間也不會又冒出來（還原備份後 App 會重新啟動，會再檢查）
    private val defaultsMutex = Mutex()

    @Volatile
    private var defaultsEnsured = false

    override fun observeAll(): Flow<List<FuturesContractSpec>> =
        dao.observeAll()
            .onStart { ensureDefaults() }
            .map { list -> list.map { it.toDomain() } }

    override suspend fun upsert(spec: FuturesContractSpec) {
        dao.upsert(spec.toEntity())
    }

    override suspend fun delete(code: String) {
        dao.delete(code)
    }

    /** 表是空的才寫入四筆預設契約 */
    private suspend fun ensureDefaults() {
        if (defaultsEnsured) return
        defaultsMutex.withLock {
            if (defaultsEnsured) return
            dao.insertDefaultsIfEmpty(FuturesContractSpec.DEFAULTS.map { it.toEntity() })
            defaultsEnsured = true
        }
    }
}

private fun FuturesContractSpecEntity.toDomain() = FuturesContractSpec(
    code = code,
    displayName = displayName,
    multiplier = multiplier,
    originalMarginPerLot = originalMarginPerLot,
    proxySymbol = proxySymbol,
    quoteCode = quoteCode,
    marginAutoUpdate = marginAutoUpdate,
    marginDate = marginDate?.let { parseStoredDate(it) },
    feePerLot = feePerLot,
    taxRatePpm = taxRatePpm
)

private fun FuturesContractSpec.toEntity() = FuturesContractSpecEntity(
    code = code,
    displayName = displayName,
    multiplier = multiplier,
    originalMarginPerLot = originalMarginPerLot,
    proxySymbol = proxySymbol,
    quoteCode = quoteCode,
    marginAutoUpdate = marginAutoUpdate,
    marginDate = marginDate?.toString(),
    feePerLot = feePerLot,
    taxRatePpm = taxRatePpm
)
