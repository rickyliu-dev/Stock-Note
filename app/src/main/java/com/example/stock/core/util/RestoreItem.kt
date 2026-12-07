package com.example.stock.core.util

import java.io.File

/**
 * 還原時一個資料庫的資料。
 *
 * @param fileName 顯示用名稱（Drive 檔名），出錯時放進訊息
 * @param downloaded 已下載到暫存資料夾的備份檔；雲端沒有此檔時為 null
 * @param localDbFile 手機上的資料庫檔（context.getDatabasePath 的結果）
 * @param currentVersion App 目前該資料庫的版本
 * @param required 缺檔時是否整個還原失敗
 */
data class RestoreItem(
    val fileName: String,
    val downloaded: File?,
    val localDbFile: File,
    val currentVersion: Int,
    val required: Boolean
)
