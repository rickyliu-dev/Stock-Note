package com.example.stock.core.data.hedge

import kotlinx.datetime.LocalDate

/**
 * hedge.db 的日期欄位存 ISO 字串（yyyy-MM-dd），沿用核心 TransactionMapper 的做法：
 * 解析失敗時用 1970-01-01，不讓整個清單讀取失敗。各 RepositoryImpl 共用這一份。
 */
internal fun parseStoredDate(text: String): LocalDate =
    try {
        LocalDate.parse(text)
    } catch (e: Exception) {
        LocalDate(1970, 1, 1)
    }
