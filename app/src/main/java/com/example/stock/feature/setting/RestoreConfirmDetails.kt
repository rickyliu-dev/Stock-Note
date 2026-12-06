package com.example.stock.feature.setting

import com.example.stock.core.util.BackupInfo
import com.example.stock.core.util.CloudBackupFile
import java.time.ZoneId

/** 組出還原確認框要顯示的備份資訊（一行一項） */
object RestoreConfirmDetails {

    fun local(info: BackupInfo, zone: ZoneId = ZoneId.systemDefault()): List<String> = buildList {
        add("備份時間：${BackupTimeFormat.format(info.createdAt, zone)}")
        add("來源：本地備份檔（App ${info.appVersionName}）")
        if (info.databases.isNotEmpty()) {
            add("資料庫：" + info.databases.joinToString("、") { "${it.databaseName} v${it.userVersion}" })
        }
    }

    /** 「復原上次還原」：回到上次還原前自動保存的資料 */
    fun undo(info: BackupInfo, zone: ZoneId = ZoneId.systemDefault()): List<String> = listOf(
        "保存時間：${BackupTimeFormat.format(info.createdAt, zone)}",
        "來源：上次還原前自動保存的資料",
        "復原成功後，這份自動保存的資料會刪除。"
    )

    /** 雲端沒有的非必要資料庫標示「不變動」（還原時本機那個資料庫不動） */
    fun cloud(email: String, files: List<CloudBackupFile>, zone: ZoneId = ZoneId.systemDefault()): List<String> = buildList {
        add("來源：Google 雲端硬碟（$email）")
        add("備份時間：")
        files.forEach { file ->
            val time = file.modifiedAt?.let { BackupTimeFormat.format(it, zone) } ?: "雲端沒有備份，這個資料庫不變動"
            add("　${file.databaseName}：$time")
        }
    }
}
