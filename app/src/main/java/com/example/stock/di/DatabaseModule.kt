package com.example.stock.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.example.stock.core.data.model.AssetSnapshotDao
import com.example.stock.core.data.model.TransactionDao
import com.example.stock.dataBase.StockDatabase
import com.example.stock.dataBase.StockMigration28To29
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class) // 代表這個資料庫在 App 運行期間只會有一個實例 (Singleton)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): StockDatabase {
        return Room.databaseBuilder(
            context,
            StockDatabase::class.java,
            "stock_database"
        )
            .addMigrations(StockMigration28To29)
            .build()
    }

    @Provides
    fun provideStockDao(database: StockDatabase): TransactionDao {
        return database.transactionDao()
    }

    @Provides
    fun provideAssetSnapshotDao(database: StockDatabase): AssetSnapshotDao {
        return database.assetSnapshotDao()
    }

    @Provides
    @Singleton
    fun providePreferencesDataStore(
        @ApplicationContext context: Context
    ): DataStore<Preferences> {
        return PreferenceDataStoreFactory.create(
            produceFile = {
                context.preferencesDataStoreFile("user_settings")
            }
        )
    }
}