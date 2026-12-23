package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.repository.OptionRentConfigRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** 卡 57：收租參數的假 repository */
class FakeOptionRentConfigRepository : OptionRentConfigRepository {
    val config = MutableStateFlow(OptionRentConfig.DEFAULT)

    override fun observe(): Flow<OptionRentConfig> = config

    override suspend fun save(config: OptionRentConfig) {
        this.config.value = config
    }

    override suspend fun reset() {
        config.value = OptionRentConfig.DEFAULT
    }
}
