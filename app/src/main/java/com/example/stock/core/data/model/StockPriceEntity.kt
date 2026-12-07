package com.example.stock.core.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "stock_prices")
data class StockPriceEntity(
    @PrimaryKey val symbol: String,
    val price: Double,
    val change: Double,
    val changePercent: Double
)
