package com.example.stock.core.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class CloudBackupInspectionTest {

    private val time = Instant.parse("2026-12-06T07:34:00Z")

    private fun stock(modifiedAt: Instant?) =
        CloudBackupFile("stock_database", "stock_database.personal.db", required = true, modifiedAt = modifiedAt)

    private fun hedge(modifiedAt: Instant?) =
        CloudBackupFile("hedge_database", "hedge_database.personal.db", required = false, modifiedAt = modifiedAt)

    @Test
    fun `所有資料庫雲端都有備份時可以還原`() {
        val files = listOf(hedge(time), stock(time))

        assertEquals(CloudBackupInspection.Ready(files), CloudBackupInspection.from(files))
    }

    @Test
    fun `非必要資料庫雲端沒有備份時仍可還原`() {
        val files = listOf(hedge(null), stock(time))

        assertEquals(CloudBackupInspection.Ready(files), CloudBackupInspection.from(files))
    }

    @Test
    fun `必要資料庫雲端沒有備份時拒絕並說明是雲端找不到`() {
        val result = CloudBackupInspection.from(listOf(hedge(time), stock(null)))

        assertEquals(
            CloudBackupInspection.Rejected(
                RestoreResult.MissingRequired("stock_database.personal.db", BackupSource.CLOUD)
            ),
            result
        )
    }
}
