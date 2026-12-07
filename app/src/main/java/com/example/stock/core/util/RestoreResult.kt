package com.example.stock.core.util

/** 還原結果；失敗時 userMessage 可直接顯示給使用者 */
sealed interface RestoreResult {
    val userMessage: String

    data object Success : RestoreResult {
        override val userMessage = "還原成功，正在重啟..."
    }

    /** source 由呼叫端標明（RestorePlanner 不知道來源，預設 FILE；雲端還原改成 CLOUD） */
    data class MissingRequired(val fileName: String, val source: BackupSource = BackupSource.FILE) : RestoreResult {
        override val userMessage = when (source) {
            BackupSource.CLOUD -> "雲端找不到這個版本的備份檔（$fileName）"
            BackupSource.FILE -> "備份檔中找不到必要的檔案（$fileName）"
        }
    }

    data class NewerVersion(val fileName: String, val backupVersion: Int, val appVersion: Int) : RestoreResult {
        override val userMessage = "備份來自較新版本的 App，請先更新 App"
    }

    data class InvalidFile(val fileName: String) : RestoreResult {
        override val userMessage = "備份檔損毀或格式不正確（$fileName）"
    }

    data class Failed(val reason: String) : RestoreResult {
        override val userMessage = "還原失敗：$reason"
    }
}
