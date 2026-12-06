package com.example.stock.core.util

import android.content.Context
import android.net.Uri
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 還原前自動保存目前的資料（雜項 22 第二階段），讓還原錯了可以「復原上次還原」。
 * 存在 App 私有 files 目錄，只保留最近一份；格式與本地備份 zip 相同，復原沿用 LocalBackupManager。
 */
@Singleton
class PreRestoreBackup @Inject constructor(
    @ApplicationContext private val context: Context,
    private val zipWriter: BackupZipWriter
) {
    private companion object {
        const val TAG = "PreRestoreBackup"
        const val WORK_DIR = "pre_restore_tmp"
    }

    private val store = PreRestoreBackupStore(File(context.filesDir, PreRestoreBackupStore.DIR_NAME))

    /** 保存目前的資料；成功回傳 true（失敗時舊的那份不動，呼叫端應中止還原） */
    suspend fun save(): Boolean = withContext(Dispatchers.IO) {
        try {
            val temp = store.tempFile()
            try {
                zipWriter.write(temp.outputStream(), File(context.cacheDir, WORK_DIR))
                store.commit(temp)
            } finally {
                temp.delete()
            }
            Log.d(TAG, "還原前已自動保存目前的資料")
            true
        } catch (e: Exception) {
            Log.e(TAG, "還原前自動保存失敗", e)
            false
        }
    }

    /** 保存的時間；沒有保存的資料時為 null */
    suspend fun savedAt(): Instant? = withContext(Dispatchers.IO) { store.savedAt() }

    /** 給 LocalBackupManager 讀取用的 uri（file://） */
    fun uri(): Uri = Uri.fromFile(store.file)

    /** 復原成功後刪掉，入口跟著消失 */
    fun delete() {
        store.delete()
    }
}
