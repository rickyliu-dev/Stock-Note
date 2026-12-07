package com.example.stock.dataBase

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.stock.core.data.model.AccountEntity
import com.example.stock.core.data.model.AssetSnapshotEntity
import com.example.stock.core.data.model.AssetSnapshotDao
import com.example.stock.core.data.model.Converters
import com.example.stock.core.data.model.StockPriceEntity
import com.example.stock.core.data.model.Transaction
import com.example.stock.core.data.model.TransactionDao

@Database(
    entities = [Transaction::class, StockPriceEntity::class, AccountEntity::class, AssetSnapshotEntity::class],
    version = 29,
    autoMigrations = [
        AutoMigration(from = 25, to = 26), // 新增 transactions (accountId, symbol, date) 索引
        AutoMigration(from = 26, to = 27), // 新增 asset_snapshots 資產走勢表
        AutoMigration(from = 27, to = 28)  // asset_snapshots 新增 investedCapital（雜項 12）
        // 28 → 29：只改資料（台股代號去後綴），手寫 StockMigration28To29，在 DatabaseModule 加入
    ]
)
@TypeConverters(Converters::class)
abstract class StockDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun assetSnapshotDao(): AssetSnapshotDao
}
