package com.example.stock.core.data.hedge

import com.example.stock.core.domain.debt.PledgeCompany
import com.example.stock.dataBase.SchemaSqliteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** v34 → v35（質押公司）：舊質押照名稱建公司並歸過去，其他欄位和貸款都不動；數字都是編的 */
class HedgeMigration34To35Test {

    // 23.json ~ 34.json 還不在 repo：用 22.json 建表，再跑 22 → 23 → … → 34
    private val database = SchemaSqliteDatabase("com.example.stock.core.data.hedge.HedgeDatabase/22.json")

    @Before
    fun setUp() {
        listOf(
            HedgeMigration22To23, HedgeMigration23To24, HedgeMigration24To25, HedgeMigration25To26,
            HedgeMigration26To27, HedgeMigration27To28, HedgeMigration28To29, HedgeMigration29To30,
            HedgeMigration30To31, HedgeMigration31To32, HedgeMigration32To33, HedgeMigration33To34
        ).forEach { it.migrate(database.db) }
    }

    @After
    fun tearDown() = database.close()

    private fun insertPledge(id: Long, name: String, ratePpm: Long, startDate: String, symbol: String = "'0050'", shares: String = "2000") =
        database.exec(
            "INSERT INTO debt_record (id, type, name, principal, annualRatePpm, startDate, termMonths, monthlyPayment, " +
                "pledgedSymbol, pledgedShares, note, interestMethod) VALUES " +
                "($id, 'PLEDGE', '$name', ${id * 10_000}, $ratePpm, '$startDate', NULL, NULL, $symbol, $shares, '備註$id', 'MONTHLY')"
        )

    private val oldColumns = "SELECT id, type, name, principal, annualRatePpm, startDate, termMonths, monthlyPayment, " +
        "pledgedSymbol, pledgedShares, note, interestMethod FROM debt_record ORDER BY id"

    private fun insertSamples() {
        insertPledge(2, "測試　證金", 30_000, "2026-05-01")
        insertPledge(3, "測試證金", 30_000, "2026-03-01")
        insertPledge(5, "ABC 證券", 25_000, "2026-01-01")
        insertPledge(6, "abc證券", 28_000, "2026-02-01", symbol = "NULL", shares = "NULL")
        insertPledge(7, "O''Neil", 0, "2026-04-01")
        database.exec(
            "INSERT INTO debt_record (id, type, name, principal, annualRatePpm, startDate, termMonths, monthlyPayment, " +
                "pledgedSymbol, pledgedShares, note, interestMethod) VALUES " +
                "(4, 'LOAN', '測試證金', 90000, 12000, '2025-01-01', 60, 1500, NULL, NULL, '', 'ACTUAL_DAYS')"
        )
    }

    @Test
    fun `同名的質押歸到同一家，名稱用最早那筆，年利率都一樣才帶預設`() {
        insertSamples()

        HedgeMigration34To35.migrate(database.db)

        assertEquals(
            listOf("1|ABC 證券|COMBINED|null", "2|測試證金|COMBINED|30000", "3|O'Neil|COMBINED|null"),
            database.rows("SELECT id, name, ratioMode, defaultRatePpm FROM pledge_company ORDER BY id")
        )
        assertEquals(
            listOf("2|2", "3|2", "4|null", "5|1", "6|1", "7|3"),
            database.rows("SELECT id, pledgeCompanyId FROM debt_record ORDER BY id")
        )
    }

    @Test
    fun `負債原本的欄位一個都不變，之後可以照常新增`() {
        insertSamples()
        val before = database.rows(oldColumns)

        HedgeMigration34To35.migrate(database.db)

        assertEquals(before, database.rows(oldColumns))
        database.exec("INSERT INTO pledge_company (name, ratioMode, defaultRatePpm) VALUES ('新的', 'SEPARATE', NULL)")
        assertEquals(listOf("4"), database.rows("SELECT id FROM pledge_company WHERE name = '新的'"))
    }

    @Test
    fun `沒有質押時只建空表`() {
        HedgeMigration34To35.migrate(database.db)
        assertEquals(listOf("0"), database.rows("SELECT COUNT(*) FROM pledge_company"))
    }

    /** SQL 的同名判斷要和 PledgeCompany.keyOf 一致 */
    @Test
    fun `每家公司的名稱用 keyOf 看都不重複，質押名稱和公司名稱是同一家`() {
        insertSamples()
        HedgeMigration34To35.migrate(database.db)
        val keys = database.rows("SELECT name FROM pledge_company").map(PledgeCompany::keyOf)
        assertEquals(keys.distinct(), keys)
        database.rows(
            "SELECT d.name, c.name FROM debt_record d JOIN pledge_company c ON c.id = d.pledgeCompanyId"
        ).forEach { row ->
            val (pledge, company) = row.split("|")
            assertEquals(PledgeCompany.keyOf(company), PledgeCompany.keyOf(pledge))
        }
    }

    @Test
    fun `v34 手機設定裡選的單筆，接到對的公司`() {
        val companies = listOf(PledgeCompany(1, "ABC 證券"), PledgeCompany(2, "測試證金"))
        assertEquals(listOf(2L), separateCompanyIds(companies, setOf("測試證金", "已經刪掉的")))
        assertEquals(listOf(1L), separateCompanyIds(companies, setOf(PledgeCompany.keyOf("abc證券"))))
    }
}
