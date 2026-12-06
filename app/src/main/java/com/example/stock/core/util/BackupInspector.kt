package com.example.stock.core.util

import java.io.File
import java.io.InputStream
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.zip.ZipException

/**
 * 本地備份 zip 還原前的檢查（雜項 22）：解壓到 workDir → 讀 manifest → 用 RestorePlanner.check 檢查版本與缺檔。
 * 不依賴 Android，不會動到本機資料庫檔；結束時一定刪除 workDir。
 *
 * 檢查通過不代表之後一定還原成功（檔案可能在確認期間被換掉），實際還原仍由 RestorePlanner 再檢查一次。
 */
object BackupInspector {

    fun inspect(
        input: InputStream,
        workDir: File,
        targets: List<BackupInspectionTarget>
    ): BackupInspection {
        try {
            workDir.deleteRecursively()
            workDir.mkdirs()
            input.use { BackupZip.extract(it, workDir) }

            val manifest = BackupZip.readManifest(workDir)
                ?: return BackupInspection.Rejected(RestoreResult.InvalidFile(BackupManifest.FILE_NAME))

            val items = targets.map { target ->
                BackupZip.restoreItem(
                    extractedDir = workDir,
                    databaseName = target.databaseName,
                    localDbFile = target.localDbFile,
                    currentVersion = target.currentVersion,
                    required = target.required
                )
            }
            RestorePlanner.check(items)?.let { return BackupInspection.Rejected(it) }

            return BackupInspection.Ready(
                BackupInfo(
                    createdAt = parseInstant(manifest.createdAt),
                    appVersionName = manifest.appVersionName,
                    databases = manifest.databases
                )
            )
        } catch (e: UnsafeZipEntryException) {
            return BackupInspection.Rejected(RestoreResult.InvalidFile(e.entryName))
        } catch (e: ZipException) {
            return BackupInspection.Rejected(RestoreResult.InvalidFile("zip"))
        } finally {
            workDir.deleteRecursively()
        }
    }

    private fun parseInstant(text: String): Instant? =
        try {
            Instant.parse(text)
        } catch (e: DateTimeParseException) {
            null
        }
}
