package com.example.stock.core.domain.totalasset

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate

class FakeOtherAssetRepository(initial: List<OtherAsset> = emptyList()) : OtherAssetRepository {

    private val state = MutableStateFlow(initial)
    val items: List<OtherAsset> get() = state.value

    override fun observeAll(): Flow<List<OtherAsset>> = state

    override suspend fun add(name: String, isCash: Boolean, createdOn: LocalDate, first: OtherAssetValue) = state.update { list ->
        list + OtherAsset(id = (list.maxOfOrNull { it.id } ?: 0L) + 1, name = name, isCash = isCash, createdOn = createdOn, values = listOf(first))
    }

    override suspend fun update(id: Long, name: String, isCash: Boolean, value: OtherAssetValue?) = change(id) { asset ->
        val values = if (value == null) asset.values else asset.values.filter { it.date != value.date } + value
        asset.copy(name = name, isCash = isCash, values = values.sortedBy { it.date })
    }

    override suspend fun stopCounting(id: Long, date: LocalDate) = change(id) { it.copy(endDate = date) }

    override suspend fun deleteWithHistory(id: Long) = state.update { list -> list.filter { it.id != id } }

    private fun change(id: Long, block: (OtherAsset) -> OtherAsset) =
        state.update { list -> list.map { if (it.id == id) block(it) else it } }
}
