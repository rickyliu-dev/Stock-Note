package com.example.stock.core.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.stock.core.domain.model.TransactionType

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("accountId"),
        // 明細頁依 帳戶 + 股票代號 查詢，並依日期排序
        Index(value = ["accountId", "symbol", "date"])
    ]
)
data class Transaction(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val accountId: Long = 1L,
    val type: TransactionType = TransactionType.BUY,
    // 股票代號
    val symbol: String = "",
    // 名稱
    val name: String = "",
    val price: Double = 0.0,
    val shares: Int = 0,
    val date: String = "",
    // 手續費
    val fee: Double = 0.0,
    // 證交稅 (僅賣出時使用)
    val tax: Double = 0.0,
    val note: String = "",
    // 股息
    val dividend: Double = 0.0,
    // 總金額
    val total: Double = 0.0,
    // 參與除權/除息的股數
    val participatingShares: Int = 0
)
