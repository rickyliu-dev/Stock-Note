package com.example.stock.core.data.model

import com.example.stock.core.domain.model.AssetSnapshot

/** AssetSnapshotEntity（資料表）↔ AssetSnapshot（業務模型），欄位一對一（雜項 26） */
object AssetSnapshotMapper {

    fun toDomain(entity: AssetSnapshotEntity): AssetSnapshot = AssetSnapshot(
        accountId = entity.accountId,
        date = entity.date,
        totalAssets = entity.totalAssets,
        cashBalance = entity.cashBalance,
        investedCapital = entity.investedCapital
    )

    fun toEntity(snapshot: AssetSnapshot): AssetSnapshotEntity = AssetSnapshotEntity(
        accountId = snapshot.accountId,
        date = snapshot.date,
        totalAssets = snapshot.totalAssets,
        cashBalance = snapshot.cashBalance,
        investedCapital = snapshot.investedCapital
    )
}
