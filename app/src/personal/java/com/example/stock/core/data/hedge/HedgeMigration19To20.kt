package com.example.stock.core.data.hedge

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v19 → v20（建議 SC／SP 點位，2026-12-15）：option_rent_config 加 strikeIntervalPoints（履約價間距，點，預設 50）。
 * 和 18 → 19 一樣手寫：17／18／19.json 還沒 commit，AutoMigration 產生不了。
 */
object HedgeMigration19To20 : Migration(19, 20) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `option_rent_config` ADD COLUMN `strikeIntervalPoints` INTEGER NOT NULL DEFAULT 50")
    }
}
