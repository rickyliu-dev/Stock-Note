package com.example.stock.core.domain.dividend.repository

import com.example.stock.core.domain.dividend.model.ExDividendEvent
import kotlinx.coroutines.flow.Flow

/**
 * 除息預告（配息提醒，2026-12-15）。預告表只列還沒除息的，所以抓到的會留著，
 * 過了除息日還要提醒記股息；太舊的（除息日超過三個月）才丟掉。
 */
interface ExDividendScheduleRepository {

    val events: Flow<List<ExDividendEvent>>

    /** 按過「不用再提醒」的提醒 key */
    val dismissed: Flow<Set<String>>

    /**
     * 重新抓預告表。
     * @param minAgeSeconds 上次抓到現在不到這麼久就不抓
     * @return 抓不到時的說明文字；成功或略過是 null
     */
    suspend fun refresh(minAgeSeconds: Long = 0L): String?

    suspend fun dismiss(key: String)
}
