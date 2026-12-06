package com.example.stock.feature.setting

import android.net.Uri
import com.example.stock.core.util.BackupInfo

/**
 * 檢查通過、等待使用者在確認框按「還原」的本地備份檔。
 *
 * @param isUndo true ＝「復原上次還原」（uri 是還原前自動保存的那份）：不再自動保存，成功後刪掉那份
 */
data class PendingLocalRestore(
    val uri: Uri,
    val info: BackupInfo,
    val isUndo: Boolean = false
)
