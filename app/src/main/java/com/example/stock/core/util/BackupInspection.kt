package com.example.stock.core.util

/** 本地備份 zip 還原前的檢查結果 */
sealed interface BackupInspection {
    /** 檢查通過，可以請使用者確認後還原 */
    data class Ready(val info: BackupInfo) : BackupInspection

    /** 不能還原；result.userMessage 可直接顯示給使用者 */
    data class Rejected(val result: RestoreResult) : BackupInspection
}
