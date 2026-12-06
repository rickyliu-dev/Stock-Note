package com.example.stock.feature.setting

import com.example.stock.core.util.CloudBackupFile

/**
 * 查過雲端、等待使用者在確認框按「還原」的雲端備份。
 *
 * @param accessToken 這次授權拿到的 token，確認後用它下載（等太久過期時還原會失敗並顯示原因）
 * @param email 授權的 Google 帳號，顯示在確認框
 */
data class PendingCloudRestore(
    val accessToken: String,
    val email: String,
    val files: List<CloudBackupFile>
)
