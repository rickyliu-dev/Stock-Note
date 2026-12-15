package com.example.stock.core.domain.dividend

import com.example.stock.core.domain.dividend.model.DividendReminderKind
import com.example.stock.core.domain.dividend.model.DividendReminderSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 配息提醒設定：總開關、各種類，以及 Basic 沒有期貨選項時要不要抓預告 */
class DividendReminderSettingsTest {

    @Test
    fun `預設全部打開`() {
        val settings = DividendReminderSettings()
        assertTrue(settings.showsSpot(DividendReminderKind.UPCOMING))
        assertTrue(settings.showsSpot(DividendReminderKind.RECORD))
        assertTrue(settings.showsFutures)
    }

    @Test
    fun `總開關關掉 全部不顯示`() {
        val settings = DividendReminderSettings(enabled = false)
        assertFalse(settings.showsSpot(DividendReminderKind.UPCOMING))
        assertFalse(settings.showsFutures)
        assertFalse(settings.showsAny(futuresAvailable = true))
    }

    @Test
    fun `Basic 只剩期貨打開 等於沒有提醒 不用抓預告`() {
        val settings = DividendReminderSettings(upcoming = false, record = false, futures = true)
        assertFalse(settings.showsAny(futuresAvailable = false))
        assertTrue(settings.showsAny(futuresAvailable = true))
    }
}
