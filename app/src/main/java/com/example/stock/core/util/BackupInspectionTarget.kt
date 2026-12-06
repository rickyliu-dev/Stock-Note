package com.example.stock.core.util

import java.io.File

/**
 * 檢查備份時，App 端一個資料庫的資訊（由 BackupTarget 轉來，方便單元測試不依賴 Room）。
 *
 * @param localDbFile 手機上的資料庫檔；檢查只用來組 RestoreItem，不會讀寫它
 */
data class BackupInspectionTarget(
    val databaseName: String,
    val localDbFile: File,
    val currentVersion: Int,
    val required: Boolean
)
