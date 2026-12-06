package com.example.stock.core.util

import java.time.Instant

/**
 * 雲端（Drive appDataFolder）上一個資料庫的備份檔資訊，還原前給使用者確認用（雜項 22）。
 *
 * @param fileName Drive 上的檔名（driveFileName）
 * @param required 雲端缺這個檔時是否不能還原（BackupTarget.required）
 * @param modifiedAt 雲端檔案的修改時間；雲端沒有這個檔時為 null
 */
data class CloudBackupFile(
    val databaseName: String,
    val fileName: String,
    val required: Boolean,
    val modifiedAt: Instant?
)
