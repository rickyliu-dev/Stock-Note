package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.repository.HedgeRulesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeHedgeRulesRepository : HedgeRulesRepository {
    val rules = MutableStateFlow(HedgeRules.DEFAULT)

    override fun observe(): Flow<HedgeRules> = rules

    override suspend fun save(rules: HedgeRules) {
        this.rules.value = rules
    }

    override suspend fun reset() {
        rules.value = HedgeRules.DEFAULT
    }
}
