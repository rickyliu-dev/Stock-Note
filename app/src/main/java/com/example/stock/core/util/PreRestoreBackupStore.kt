package com.example.stock.core.util

import java.io.File
import java.io.IOException
import java.time.Instant

/**
 * 還原前自動保存的 zip 放在哪裡、怎麼換檔（雜項 22 第二階段）；不依賴 Android，方便單元測試。
 * 只保留最近一份：新的寫進暫存檔，寫完才換掉舊的，寫到一半失敗時舊的那份還在。
 *
 * @param dir App 私有 files 目錄下的資料夾（清除快取不會刪）
 */
class PreRestoreBackupStore(private val dir: File) {

    val file: File get() = File(dir, FILE_NAME)

    /** 寫新備份用的暫存檔；寫完呼叫 [commit] */
    fun tempFile(): File {
        dir.mkdirs()
        return File(dir, TEMP_FILE_NAME).apply { delete() }
    }

    /** 用寫好的暫存檔取代舊的那份；失敗時丟出 IOException，暫存檔會刪除 */
    fun commit(temp: File) {
        try {
            if (temp.length() == 0L) throw IOException("自動保存的檔案是空的")
            file.delete()
            if (!temp.renameTo(file)) throw IOException("無法儲存自動保存的檔案")
        } finally {
            temp.delete()
        }
    }

    /** 保存的時間（檔案修改時間）；沒有保存的資料時為 null */
    fun savedAt(): Instant? = file.takeIf { it.isFile && it.length() > 0 }?.let { Instant.ofEpochMilli(it.lastModified()) }

    fun delete() {
        file.delete()
    }

    companion object {
        const val DIR_NAME = "pre_restore"
        const val FILE_NAME = "pre-restore.zip"
        private const val TEMP_FILE_NAME = "pre-restore.zip.tmp"
    }
}
