package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** 預設就有四個預設契約，和正式的 Repository 第一次使用後的狀態相同 */
class FakeFuturesContractSpecRepository : FuturesContractSpecRepository {
    val specs = MutableStateFlow(FuturesContractSpec.DEFAULTS)

    override fun observeAll(): Flow<List<FuturesContractSpec>> = specs

    override suspend fun upsert(spec: FuturesContractSpec) {
        specs.value = specs.value.filterNot { it.code == spec.code } + spec
    }

    override suspend fun delete(code: String) {
        specs.value = specs.value.filterNot { it.code == code }
    }
}
