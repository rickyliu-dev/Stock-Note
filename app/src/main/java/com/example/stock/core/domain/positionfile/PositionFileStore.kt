package com.example.stock.core.domain.positionfile

/** 雲端上看得到的那一份部位檔；永遠只有一份，失敗時直接丟出例外 */
interface PositionFileStore {

    /**
     * 寫入某個帳戶的部位。同一個帳戶就更新原本的檔案；
     * 雲端那份是別的帳戶時先刪掉再建新的，連版本紀錄都不留舊帳戶的部位。
     */
    suspend fun write(accessToken: String, accountId: Long, content: String)

    /** 刪掉雲端的部位檔；本來就沒有也算成功 */
    suspend fun delete(accessToken: String)
}
