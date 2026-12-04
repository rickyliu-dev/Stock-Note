package com.example.stock.core.data.market

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * 市場資料的快取（卡 A2）。內容可以從後端重建，所以和 StockDatabase 分開，也不提供 BackupTarget。
 * 遷移規則見 docs/database-migrations.md。
 */
@Database(
    entities = [DailyCloseEntity::class, LastTradeEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2) // 新增 last_trades 上一次的成交價
    ]
)
abstract class MarketCacheDatabase : RoomDatabase() {

    abstract fun dailyCloseDao(): DailyCloseDao

    abstract fun lastTradeDao(): LastTradeDao

    companion object {
        const val DATABASE_NAME = "market_cache"
    }
}
