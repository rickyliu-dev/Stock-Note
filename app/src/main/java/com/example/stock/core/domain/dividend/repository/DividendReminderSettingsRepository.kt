package com.example.stock.core.domain.dividend.repository

import com.example.stock.core.domain.dividend.model.DividendReminderSettings
import kotlinx.coroutines.flow.Flow

/** 配息提醒的開關（設定頁「配息提醒」） */
interface DividendReminderSettingsRepository {

    val settings: Flow<DividendReminderSettings>

    suspend fun update(settings: DividendReminderSettings)
}
