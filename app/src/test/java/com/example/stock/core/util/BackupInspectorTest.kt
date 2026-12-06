package com.example.stock.core.util

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupInspectorTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun sqliteBytes(userVersion: Int, marker: String): ByteArray {
        val header = ByteBuffer.allocate(100)
        header.put("SQLite format 3\u0000".toByteArray(Charsets.US_ASCII))
        header.putInt(60, userVersion)
        return header.array() + marker.toByteArray()
    }

    private fun manifestJson(createdAt: String = "2026-12-06T07:34:00.262782Z") =
        BackupManifest(
            formatVersion = 1,
            appVersionName = "0.1.3",
            createdAt = createdAt,
            databases = listOf(
                BackupManifestDatabase("hedge_database", "hedge_database.db", 10),
                BackupManifestDatabase("stock_database", "stock_database.db", 29)
            )
        ).toJson().toByteArray()

    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { out ->
            entries.forEach { (name, data) ->
                out.putNextEntry(ZipEntry(name))
                out.write(data)
                out.closeEntry()
            }
        }
        return bytes.toByteArray()
    }

    private fun validZip(createdAt: String = "2026-12-06T07:34:00.262782Z") = zip(
        BackupManifest.FILE_NAME to manifestJson(createdAt),
        "stock_database.db" to sqliteBytes(29, "backup-stock"),
        "hedge_database.db" to sqliteBytes(10, "backup-hedge")
    )

    /** 本機資料庫檔：內容是 local-xxx，檢查後要完全不變 */
    private fun localDb(name: String, version: Int): File =
        File(tmp.newFolder("databases-$name"), name).apply { writeBytes(sqliteBytes(version, "local-$name")) }

    private fun targets(stockVersion: Int = 29, hedgeVersion: Int = 11): List<BackupInspectionTarget> = listOf(
        BackupInspectionTarget("stock_database", localDb("stock_database", stockVersion), stockVersion, required = true),
        BackupInspectionTarget("hedge_database", localDb("hedge_database", hedgeVersion), hedgeVersion, required = false)
    )

    private fun inspect(bytes: ByteArray, targets: List<BackupInspectionTarget> = targets(), workDir: File = File(tmp.root, "work")) =
        BackupInspector.inspect(ByteArrayInputStream(bytes), workDir, targets)

    @Test
    fun `有效的備份回傳 manifest 的時間、App 版本與資料庫版本`() {
        val result = inspect(validZip())

        assertTrue(result is BackupInspection.Ready)
        val info = (result as BackupInspection.Ready).info
        assertEquals(Instant.parse("2026-12-06T07:34:00.262782Z"), info.createdAt)
        assertEquals("0.1.3", info.appVersionName)
        assertEquals(
            listOf("hedge_database" to 10, "stock_database" to 29),
            info.databases.map { it.databaseName to it.userVersion }
        )
    }

    @Test
    fun `檢查不會改動本機資料庫檔`() {
        val targets = targets()
        val before = targets.map { it.localDbFile.readBytes() }

        inspect(validZip(), targets)

        targets.zip(before).forEach { (target, bytes) ->
            assertArrayEquals(bytes, target.localDbFile.readBytes())
        }
    }

    @Test
    fun `檢查結束後刪除暫存資料夾`() {
        val workDir = File(tmp.root, "work")

        inspect(validZip(), workDir = workDir)

        assertFalse(workDir.exists())
    }

    @Test
    fun `沒有 manifest 回傳無效檔案`() {
        val bytes = zip("stock_database.db" to sqliteBytes(29, "backup-stock"))

        val result = inspect(bytes)

        assertEquals(BackupInspection.Rejected(RestoreResult.InvalidFile(BackupManifest.FILE_NAME)), result)
    }

    @Test
    fun `不是 zip 的檔案回傳無效檔案`() {
        val result = inspect("這不是 zip".toByteArray())

        assertTrue(result is BackupInspection.Rejected)
        assertTrue((result as BackupInspection.Rejected).result is RestoreResult.InvalidFile)
    }

    @Test
    fun `備份版本比 App 新時拒絕`() {
        val result = inspect(validZip(), targets(stockVersion = 28))

        assertEquals(
            BackupInspection.Rejected(RestoreResult.NewerVersion("stock_database.db", 29, 28)),
            result
        )
    }

    @Test
    fun `缺少必要的資料庫時拒絕`() {
        val bytes = zip(
            BackupManifest.FILE_NAME to manifestJson(),
            "hedge_database.db" to sqliteBytes(10, "backup-hedge")
        )

        val result = inspect(bytes)

        assertEquals(BackupInspection.Rejected(RestoreResult.MissingRequired("stock_database.db")), result)
    }

    @Test
    fun `有不安全檔名時拒絕並刪除暫存資料夾`() {
        val workDir = File(tmp.root, "work")
        val bytes = zip(
            BackupManifest.FILE_NAME to manifestJson(),
            "../evil.db" to "x".toByteArray()
        )

        val result = inspect(bytes, workDir = workDir)

        assertEquals(BackupInspection.Rejected(RestoreResult.InvalidFile("../evil.db")), result)
        assertFalse(workDir.exists())
    }

    @Test
    fun `manifest 時間格式讀不懂時 createdAt 為 null 但仍可還原`() {
        val result = inspect(validZip(createdAt = "昨天"))

        assertTrue(result is BackupInspection.Ready)
        assertNull((result as BackupInspection.Ready).info.createdAt)
    }
}
