package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.OptionEntry
import com.example.stock.core.domain.hedge.model.OptionExpiryKind
import com.example.stock.core.domain.hedge.model.OptionSettlementRatio
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import com.example.stock.core.domain.hedge.repository.OptionSpreadRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class OptionSpreadRepositoryImpl @Inject constructor(
    private val dao: OptionSpreadDao
) : OptionSpreadRepository {

    override fun observeAll(): Flow<List<OptionSpread>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getById(id: Long): OptionSpread? = dao.getById(id)?.toDomain()

    override suspend fun add(spread: OptionSpread): Long = dao.insert(spread.toEntity())

    override suspend fun update(spread: OptionSpread) = dao.update(spread.toEntity())

    override suspend fun delete(id: Long) = dao.deleteById(id)
}

private fun OptionSpreadEntity.toDomain() = OptionSpread(
    id = id,
    openDate = parseStoredDate(openDate),
    // 不認得的值當成 Call，不讓整個清單讀取失敗
    type = OptionSpreadType.entries.firstOrNull { it.name == type } ?: OptionSpreadType.CALL,
    sellStrike = sellStrike,
    buyStrike = buyStrike,
    sets = sets,
    premiumTimes100 = premiumTimes100,
    closeDate = closeDate?.let { parseStoredDate(it) },
    realizedPnl = realizedPnl,
    takeProfitDate = takeProfitDate?.let { parseStoredDate(it) },
    takeProfitAmount = takeProfitAmount,
    note = note,
    expiryDate = expiryDate?.let { parseStoredDate(it) },
    takeProfitSpendBp = takeProfitSpendBp,
    settlementRatio = settlementRatio(),
    entry = entry()
)

private fun OptionSpreadEntity.settlementRatio(): OptionSettlementRatio? {
    val keep = rentKeepBp ?: return null
    val buyBack = rentBuyBackBp ?: return null
    return OptionSettlementRatio(rentKeepBp = keep, rentBuyBackBp = buyBack, reserveSpendBp = reserveSpendBp)
}

/** 四欄缺一個（或種類不認得）就當成沒有，最大獲利照舊紀錄不扣，不讓整個清單讀取失敗 */
private fun OptionSpreadEntity.entry(): OptionEntry? {
    val sell = sellPremiumTimes100 ?: return null
    val buy = buyPremiumTimes100 ?: return null
    val kind = OptionExpiryKind.entries.firstOrNull { it.name == expiryKind } ?: return null
    val fee = feePerLot ?: return null
    return OptionEntry(sellPremiumTimes100 = sell, buyPremiumTimes100 = buy, kind = kind, feePerLot = fee)
}

private fun OptionSpread.toEntity() = OptionSpreadEntity(
    id = id,
    openDate = openDate.toString(),
    type = type.name,
    sellStrike = sellStrike,
    buyStrike = buyStrike,
    sets = sets,
    premiumTimes100 = premiumTimes100,
    closeDate = closeDate?.toString(),
    realizedPnl = realizedPnl,
    takeProfitDate = takeProfitDate?.toString(),
    takeProfitAmount = takeProfitAmount,
    note = note,
    expiryDate = expiryDate?.toString(),
    takeProfitSpendBp = takeProfitSpendBp,
    rentKeepBp = settlementRatio?.rentKeepBp,
    rentBuyBackBp = settlementRatio?.rentBuyBackBp,
    reserveSpendBp = settlementRatio?.reserveSpendBp,
    sellPremiumTimes100 = entry?.sellPremiumTimes100,
    buyPremiumTimes100 = entry?.buyPremiumTimes100,
    expiryKind = entry?.kind?.name,
    feePerLot = entry?.feePerLot
)
