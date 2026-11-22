package com.example.stock.core.data.hedge

import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * HedgeDatabase 5 → 6（卡 3-6）：AutoMigration 加完 futures_contract_spec.quoteCode 欄位與 futures_quote 表後，
 * 替既有的四個預設契約補上期交所代碼（SRF、TMF、MTX、TX 在期交所資料裡的代碼和本 App 相同，2026-11-21 實測）。
 * 使用者自己新增的契約不動，維持 null（不自動抓），需要時在契約設定頁填。
 */
class HedgeMigration5To6 : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
        db.execSQL(FILL_DEFAULT_QUOTE_CODES_SQL)
    }

    companion object {
        /** 全新安裝時 FuturesContractSpecDao.insertDefaultsIfEmpty 也用這一句 */
        const val FILL_DEFAULT_QUOTE_CODES_SQL =
            "UPDATE futures_contract_spec SET quoteCode = code " +
                "WHERE quoteCode IS NULL AND code IN ('SRF', 'TMF', 'MTX', 'TX')"
    }
}
