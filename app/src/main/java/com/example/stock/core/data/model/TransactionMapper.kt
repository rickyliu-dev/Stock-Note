package com.example.stock.core.data.model

import kotlinx.datetime.LocalDate
import com.example.stock.core.domain.model.TransactionItem

/**
 * 將資料庫 Entity 轉換為 UI Model，以及反向轉換
 */
object TransactionMapper {
    fun toItem(entity: Transaction): TransactionItem {
        return TransactionItem(
            id = entity.id,
            accountId = entity.accountId,
            type = entity.type,
            symbol = entity.symbol,
            name = entity.name,
            price = entity.price,
            shares = entity.shares,
            date = try {
                LocalDate.parse(entity.date)
            } catch (e: Exception) {
                LocalDate(1970, 1, 1) // 或者其他預設值
            },
            fee = entity.fee,
            tax = entity.tax,
            note = entity.note,
            dividend = entity.dividend,
            total = entity.total,
            participatingShares = entity.participatingShares
        )
    }

    fun toEntity(item: TransactionItem): Transaction {
        return Transaction(
            id = item.id,
            accountId = item.accountId,
            type = item.type,
            symbol = item.symbol,
            name = item.name,
            price = item.price,
            shares = item.shares,
            date = item.date.toString(), // LocalDate.toString() 預設就是 ISO 格式
            fee = item.fee,
            tax = item.tax,
            note = item.note,
            dividend = item.dividend,
            total = item.total,
            participatingShares = item.participatingShares
        )
    }
}
