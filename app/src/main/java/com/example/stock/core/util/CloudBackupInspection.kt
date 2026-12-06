package com.example.stock.core.util

/** 雲端還原前的檢查結果（只查檔案資訊，不下載） */
sealed interface CloudBackupInspection {
    /** 可以請使用者確認後還原；files 含雲端沒有的非必要資料庫（modifiedAt = null，還原時本機不動） */
    data class Ready(val files: List<CloudBackupFile>) : CloudBackupInspection

    /** 不能還原；result.userMessage 可直接顯示給使用者 */
    data class Rejected(val result: RestoreResult) : CloudBackupInspection

    companion object {
        /** 必要的資料庫雲端沒有備份就拒絕（與 RestorePlanner.check 的缺檔規則相同） */
        fun from(files: List<CloudBackupFile>): CloudBackupInspection {
            val missing = files.firstOrNull { it.required && it.modifiedAt == null }
            return if (missing != null) {
                Rejected(RestoreResult.MissingRequired(missing.fileName, BackupSource.CLOUD))
            } else {
                Ready(files)
            }
        }
    }
}
