package com.example.stock.core.util

import java.time.Instant

/**
 * 還原前給使用者確認的備份資訊（從本地 zip 的 manifest.json 讀出）。
 *
 * @param createdAt 備份建立時間；manifest 的時間格式讀不懂時為 null
 * @param appVersionName 建立備份的 App versionName
 * @param databases 備份裡的資料庫與版本（依 manifest 順序）
 */
data class BackupInfo(
    val createdAt: Instant?,
    val appVersionName: String,
    val databases: List<BackupManifestDatabase>
)
