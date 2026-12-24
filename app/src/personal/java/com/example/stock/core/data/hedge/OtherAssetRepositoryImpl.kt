package com.example.stock.core.data.hedge

import com.example.stock.core.domain.totalasset.OtherAsset
import com.example.stock.core.domain.totalasset.OtherAssetRepository
import com.example.stock.core.domain.totalasset.OtherAssetValue
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.datetime.LocalDate

/** 自己新增的其他資產（2026-12-24）：存在避險資料庫，跟著備份 */
@Singleton
class OtherAssetRepositoryImpl @Inject constructor(
    private val dao: OtherAssetDao
) : OtherAssetRepository {

    override fun observeAll(): Flow<List<OtherAsset>> =
        combine(dao.observeAssets(), dao.observeValues()) { assets, values -> toOtherAssets(assets, values) }
            .distinctUntilChanged()

    override suspend fun add(name: String, isCash: Boolean, createdOn: LocalDate, first: OtherAssetValue) = dao.add(
        asset = OtherAssetEntity(name = name, createdOn = createdOn.toString(), endDate = null, isCash = isCash),
        startDate = first.date.toString(),
        amount = first.amount
    )

    override suspend fun update(id: Long, name: String, isCash: Boolean, value: OtherAssetValue?) = dao.update(
        id = id,
        name = name,
        isCash = isCash,
        value = value?.let { OtherAssetValueEntity(assetId = id, date = it.date.toString(), amount = it.amount) }
    )

    override suspend fun stopCounting(id: Long, date: LocalDate) = dao.setEndDate(id, date.toString())

    override suspend fun deleteWithHistory(id: Long) = dao.deleteWithValues(id)
}

/** 兩張表各自通知，中間可能有一瞬間對不上：還沒讀到金額的項目先不列 */
internal fun toOtherAssets(assets: List<OtherAssetEntity>, values: List<OtherAssetValueEntity>): List<OtherAsset> {
    val byAsset = values.groupBy { it.assetId }
    return assets.mapNotNull { asset ->
        val history = byAsset[asset.id] ?: return@mapNotNull null
        OtherAsset(
            id = asset.id,
            name = asset.name,
            createdOn = parseStoredDate(asset.createdOn),
            endDate = asset.endDate?.let { parseStoredDate(it) },
            isCash = asset.isCash,
            values = history.map { OtherAssetValue(parseStoredDate(it.date), it.amount) }.sortedBy { it.date }
        )
    }
}
