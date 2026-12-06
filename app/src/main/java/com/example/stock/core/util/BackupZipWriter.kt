package com.example.stock.core.util

import android.content.Context
import android.util.Log
import com.example.stock.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.OutputStream
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 把所有 BackupTarget 打包成備份 zip（manifest.json ＋ 每個資料庫一個 .db）。
 * 本地備份（存到使用者選的位置）與還原前自動保存（雜項 22）共用。
 */
@Singleton
class BackupZipWriter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val backupTargets: Set<@JvmSuppressWildcards BackupTarget>
) {
    private companion object {
        const val TAG = "BackupZipWriter"
    }

    /**
     * 寫出備份 zip 到 output，寫完會關閉 output。
     * 在 IO 執行緒呼叫；失敗時丟出例外。
     *
     * @param workDir 暫存快照的資料夾，結束時刪除；同時有兩個寫入時要用不同資料夾
     */
    fun write(output: OutputStream, workDir: File) {
        try {
            workDir.deleteRecursively()
            workDir.mkdirs()

            val files = linkedMapOf<String, File>()
            val databases = backupTargets.sortedBy { it.databaseName }.map { target ->
                val entryName = BackupZip.dbEntryName(target.databaseName)
                val snapshot = File(workDir, entryName)
                DatabaseSnapshot.checkpoint(target.database)
                DatabaseSnapshot.copy(context.getDatabasePath(target.databaseName), snapshot)
                files[entryName] = snapshot
                BackupManifestDatabase(
                    databaseName = target.databaseName,
                    fileName = entryName,
                    userVersion = RestorePlanner.readUserVersion(snapshot)
                        ?: target.database.openHelper.readableDatabase.version
                )
            }
            val manifest = BackupManifest(
                formatVersion = BackupManifest.CURRENT_FORMAT_VERSION,
                appVersionName = BuildConfig.VERSION_NAME,
                createdAt = Instant.now().toString(),
                databases = databases
            )

            output.use { BackupZip.write(it, manifest, files) }
            Log.d(TAG, "備份 zip 完成：${databases.joinToString { "${it.fileName}(v${it.userVersion})" }}")
        } finally {
            workDir.deleteRecursively()
        }
    }
}
