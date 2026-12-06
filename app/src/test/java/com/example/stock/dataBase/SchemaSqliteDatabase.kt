package com.example.stock.dataBase

import androidx.sqlite.db.SupportSQLiteDatabase
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import org.json.JSONObject

/**
 * 遷移 SQL 測試用（雜項 19）：照 Room 匯出的 schema JSON 在記憶體 SQLite（sqlite-jdbc）建表，
 * 再把連線包成 [SupportSQLiteDatabase]，讓遷移的 migrate() 原封不動地跑。只測 SQL，不測 Room 本身。
 *
 * @param schemaFile app/schemas 底下的相對路徑，例如 "com.example.stock.dataBase.StockDatabase/28.json"
 */
class SchemaSqliteDatabase(schemaFile: String) : AutoCloseable {

    private val connection: Connection = DriverManager.getConnection("jdbc:sqlite::memory:")

    /** 傳給 Migration.migrate() 用；只轉接 execSQL(String) */
    val db: SupportSQLiteDatabase = mockk {
        every { execSQL(any<String>()) } answers { exec(firstArg()) }
    }

    init {
        val entities = JSONObject(locate(schemaFile).readText()).getJSONObject("database").getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            val table = entity.getString("tableName")
            exec(entity.getString("createSql").replace("\${TABLE_NAME}", table))
            val indices = entity.optJSONArray("indices") ?: continue
            for (j in 0 until indices.length()) {
                exec(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
        }
    }

    fun exec(sql: String) {
        connection.createStatement().use { it.execute(sql) }
    }

    /** 每列的欄位用「|」串起來，方便和預期字串比對 */
    fun rows(sql: String): List<String> =
        connection.createStatement().use { statement ->
            statement.executeQuery(sql).use { rs ->
                val columns = rs.metaData.columnCount
                buildList {
                    while (rs.next()) add((1..columns).joinToString("|") { rs.getString(it) ?: "null" })
                }
            }
        }

    override fun close() = connection.close()

    private fun locate(schemaFile: String): File =
        listOf(File("schemas", schemaFile), File("app/schemas", schemaFile)).firstOrNull { it.exists() }
            ?: error("找不到 schema：$schemaFile（工作目錄 ${File(".").absolutePath}）")
}
