package com.example.stock.core.data.hedge

import com.example.stock.core.domain.totalasset.OtherAsset
import com.example.stock.core.domain.totalasset.OtherAssetValue
import com.example.stock.dataBase.SchemaSqliteDatabase
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v37 → v38（自己新增其他資產，2026-12-24）：兩張新表是空的，舊紀錄一筆都不變，手動紀錄的負債可以是 null */
class HedgeMigration37To38Test {

    // 23.json ~ 37.json 還不在 repo：用 22.json 建表，再跑 22 → 23 → … → 37
    private val database = SchemaSqliteDatabase("com.example.stock.core.data.hedge.HedgeDatabase/22.json")

    @Before
    fun setUp() {
        listOf(
            HedgeMigration22To23, HedgeMigration23To24, HedgeMigration24To25, HedgeMigration25To26,
            HedgeMigration26To27, HedgeMigration27To28, HedgeMigration28To29, HedgeMigration29To30,
            HedgeMigration30To31, HedgeMigration31To32, HedgeMigration32To33, HedgeMigration33To34,
            HedgeMigration34To35, HedgeMigration35To36, HedgeMigration36To37
        ).forEach { it.migrate(database.db) }
        database.exec(
            "INSERT INTO total_asset_snapshot (date, futuresEquity, cash, stockValue, hasFuturesEquity, debt) " +
                "VALUES ('2026-12-18', 100, 200, 300, 1, 50), ('2026-12-19', 0, 200, 300, 0, NULL)"
        )
        database.exec("INSERT INTO total_asset_manual (date, total, debt) VALUES ('2026-10-31', 900, 310), ('2026-11-28', 1000, 0)")
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `舊的自動和手動紀錄都不變，負債 0 還是 0，新表是空的`() {
        val queries = listOf(
            "SELECT * FROM total_asset_snapshot ORDER BY date",
            "SELECT date, total, debt FROM total_asset_manual ORDER BY date"
        )
        val before = queries.map(database::rows)

        HedgeMigration37To38.migrate(database.db)

        assertEquals(before, queries.map(database::rows))
        assertEquals(listOf("0"), database.rows("SELECT COUNT(*) FROM other_asset"))
        assertEquals(listOf("0"), database.rows("SELECT COUNT(*) FROM other_asset_value"))
        assertEquals(listOf("0"), database.rows("SELECT COUNT(*) FROM sqlite_master WHERE name = 'total_asset_manual_new'"))
    }

    @Test
    fun `升級後手動紀錄可以不填負債，一天還是一筆`() {
        HedgeMigration37To38.migrate(database.db)
        database.exec("INSERT OR REPLACE INTO total_asset_manual (date, total, debt) VALUES ('2026-11-28', 1200, NULL)")
        assertEquals(
            listOf("2026-10-31|900|310", "2026-11-28|1200|null"),
            database.rows("SELECT date, total, debt FROM total_asset_manual ORDER BY date")
        )
    }

    @Test
    fun `一項一天一個金額`() {
        HedgeMigration37To38.migrate(database.db)
        database.exec("INSERT INTO other_asset (name, createdOn, endDate) VALUES ('生活費', '2026-12-24', NULL)")
        database.exec("INSERT OR REPLACE INTO other_asset_value (assetId, date, amount) VALUES (1, '2026-12-18', 100)")
        database.exec("INSERT OR REPLACE INTO other_asset_value (assetId, date, amount) VALUES (1, '2026-12-18', 200)")
        database.exec("INSERT OR REPLACE INTO other_asset_value (assetId, date, amount) VALUES (1, '2026-12-31', 300)")
        assertEquals(listOf("1|生活費|null"), database.rows("SELECT id, name, endDate FROM other_asset"))
        assertEquals(
            listOf("2026-12-18|200", "2026-12-31|300"),
            database.rows("SELECT date, amount FROM other_asset_value ORDER BY date")
        )
    }

    @Test
    fun `資料庫的兩張表組成一項；還沒讀到金額的先不列`() {
        val assets = listOf(
            OtherAssetEntity(1, "生活費", "2026-12-24", null),
            OtherAssetEntity(2, "剛新增", "2026-12-24", null),
            OtherAssetEntity(3, "已刪除", "2026-12-20", "2026-12-24")
        )
        val values = listOf(
            OtherAssetValueEntity(1, "2026-12-18", 100), OtherAssetValueEntity(1, "2026-12-31", 300),
            OtherAssetValueEntity(3, "2026-12-20", 5)
        )
        fun date(d: Int) = LocalDate(2026, 12, d)
        assertEquals(
            listOf(
                OtherAsset(1, "生活費", date(24), null, values = listOf(OtherAssetValue(date(18), 100), OtherAssetValue(date(31), 300))),
                OtherAsset(3, "已刪除", date(20), date(24), values = listOf(OtherAssetValue(date(20), 5)))
            ),
            toOtherAssets(assets, values)
        )
    }
}
