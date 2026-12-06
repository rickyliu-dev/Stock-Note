package com.example.stock.feature.setting

import com.example.stock.core.util.BackupInfo
import com.example.stock.core.util.BackupManifestDatabase
import com.example.stock.core.util.CloudBackupFile
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class RestoreConfirmDetailsTest {

    private val taipei = ZoneId.of("Asia/Taipei")

    @Test
    fun `備份時間轉成台北時間`() {
        assertEquals("2026-12-06 15:34", BackupTimeFormat.format(Instant.parse("2026-12-06T07:34:00.262782Z"), taipei))
    }

    @Test
    fun `不知道備份時間時顯示不明`() {
        assertEquals("不明", BackupTimeFormat.format(null, taipei))
    }

    @Test
    fun `本地備份顯示時間、App 版本與資料庫版本`() {
        val info = BackupInfo(
            createdAt = Instant.parse("2026-12-06T07:34:00Z"),
            appVersionName = "0.1.3",
            databases = listOf(
                BackupManifestDatabase("hedge_database", "hedge_database.db", 10),
                BackupManifestDatabase("stock_database", "stock_database.db", 29)
            )
        )

        assertEquals(
            listOf(
                "備份時間：2026-12-06 15:34",
                "來源：本地備份檔（App 0.1.3）",
                "資料庫：hedge_database v10、stock_database v29"
            ),
            RestoreConfirmDetails.local(info, taipei)
        )
    }

    @Test
    fun `雲端備份顯示帳號與每個資料庫的備份時間，雲端沒有的標示不變動`() {
        val files = listOf(
            CloudBackupFile("hedge_database", "hedge_database.personal.db", required = false, modifiedAt = null),
            CloudBackupFile("stock_database", "stock_database.personal.db", required = true,
                modifiedAt = Instant.parse("2026-12-06T07:34:00Z"))
        )

        assertEquals(
            listOf(
                "來源：Google 雲端硬碟（me@example.com）",
                "備份時間：",
                "　hedge_database：雲端沒有備份，這個資料庫不變動",
                "　stock_database：2026-12-06 15:34"
            ),
            RestoreConfirmDetails.cloud("me@example.com", files, taipei)
        )
    }

    @Test
    fun `復原上次還原顯示保存時間並說明成功後會刪除`() {
        val info = BackupInfo(
            createdAt = Instant.parse("2026-12-06T07:34:00Z"),
            appVersionName = "0.1.3",
            databases = emptyList()
        )

        assertEquals(
            listOf(
                "保存時間：2026-12-06 15:34",
                "來源：上次還原前自動保存的資料",
                "復原成功後，這份自動保存的資料會刪除。"
            ),
            RestoreConfirmDetails.undo(info, taipei)
        )
    }

    @Test
    fun `manifest 沒有列資料庫時不顯示資料庫那一行`() {
        val info = BackupInfo(createdAt = null, appVersionName = "0.1.0", databases = emptyList())

        assertEquals(
            listOf("備份時間：不明", "來源：本地備份檔（App 0.1.0）"),
            RestoreConfirmDetails.local(info, taipei)
        )
    }
}
