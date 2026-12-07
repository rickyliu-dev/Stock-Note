package com.example.stock.core.util

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile

/**
 * 還原的「檢查與覆蓋」，不依賴 Android 與 Drive，方便單元測試。
 *
 * 流程：全部檢查通過 → 暫存 → 提交 → 呼叫 beforeOverwrite（關閉資料庫）→ 換檔（見 [RestoreRecovery]）。
 * 任何一項檢查或暫存失敗，本機檔案完全不動。
 */
object RestorePlanner {

    private const val SQLITE_HEADER_SIZE = 100
    private const val USER_VERSION_OFFSET = 60L
    private val SQLITE_MAGIC = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    /**
     * 全部檢查通過後：暫存 → 提交 → 呼叫 beforeOverwrite（關閉資料庫）→ 換檔 → 刪除標記。
     * 結果只會是「全部舊」或「全部新」；中斷時由 [RestoreRecovery.recover] 在下次啟動收尾。
     * 所有資料庫檔必須在同一個資料夾（context.getDatabasePath 的結果都是）。
     */
    fun restore(items: Collection<RestoreItem>, beforeOverwrite: () -> Unit): RestoreResult =
        restore(items, ::copyWithSync, beforeOverwrite)

    /** stageCopy 可替換，讓單元測試模擬暫存階段寫檔失敗 */
    internal fun restore(
        items: Collection<RestoreItem>,
        stageCopy: (source: File, dest: File) -> Unit,
        beforeOverwrite: () -> Unit
    ): RestoreResult {
        check(items)?.let { return it }

        val toRestore = items.filter { it.downloaded != null }
        val dir = (toRestore.firstOrNull() ?: items.firstOrNull())?.localDbFile?.parentFile
            ?: return RestoreResult.Failed("沒有要還原的資料庫")
        require(toRestore.all { it.localDbFile.parentFile == dir }) { "所有資料庫檔必須在同一個資料夾" }

        // 1. 暫存：失敗就刪掉暫存檔，資料庫不關、本機完全不動
        val staged = mutableListOf<File>()
        try {
            toRestore.forEach { item ->
                val staging = RestoreRecovery.stagingFileFor(item.localDbFile)
                staged += staging
                stageCopy(item.downloaded!!, staging)
            }
            // 2. 提交：rename 成功之後就一定要換完
            RestoreRecovery.commit(dir, toRestore.map { it.localDbFile.name })
        } catch (e: Exception) {
            staged.forEach { it.delete() }
            return RestoreResult.Failed("寫入暫存檔失敗（${e.message ?: e.javaClass.simpleName}），本機資料未變更")
        }

        // 3. 換檔 4. 刪除標記
        beforeOverwrite()
        return try {
            RestoreRecovery.recover(dir)
            RestoreResult.Success
        } catch (e: Exception) {
            RestoreResult.Failed("換檔未完成，請重新開啟 App，會自動完成還原")
        }
    }

    /** 回傳第一個失敗原因；全部通過回傳 null */
    fun check(items: Collection<RestoreItem>): RestoreResult? {
        for (item in items) {
            val downloaded = item.downloaded
            if (downloaded == null || !downloaded.exists()) {
                // 非 required 缺檔（例如舊備份沒有 hedge）→ 該資料庫本機不動
                if (item.required) return RestoreResult.MissingRequired(item.fileName)
                continue
            }
            val backupVersion = readUserVersion(downloaded) ?: return RestoreResult.InvalidFile(item.fileName)
            if (backupVersion > item.currentVersion) {
                return RestoreResult.NewerVersion(item.fileName, backupVersion, item.currentVersion)
            }
        }
        return null
    }

    /** 讀 SQLite 檔頭的 user_version（offset 60，4 bytes big-endian）；不是 SQLite 檔回傳 null */
    fun readUserVersion(file: File): Int? {
        if (file.length() < SQLITE_HEADER_SIZE) return null
        RandomAccessFile(file, "r").use { raf ->
            val magic = ByteArray(SQLITE_MAGIC.size)
            raf.readFully(magic)
            if (!magic.contentEquals(SQLITE_MAGIC)) return null
            raf.seek(USER_VERSION_OFFSET)
            return raf.readInt()
        }
    }

    /** 複製並 fsync，確保暫存檔真的寫進儲存裝置 */
    private fun copyWithSync(source: File, dest: File) {
        FileInputStream(source).use { input ->
            FileOutputStream(dest).use { output ->
                input.channel.transferTo(0, input.channel.size(), output.channel)
                output.flush()
                output.channel.force(true)
            }
        }
    }
}
