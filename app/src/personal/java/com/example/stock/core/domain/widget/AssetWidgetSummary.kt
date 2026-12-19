package com.example.stock.core.domain.widget

import com.example.stock.core.domain.hedge.model.MaintenanceStatus
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import kotlinx.datetime.Instant

/**
 * 桌面小工具顯示的數字（2026-12-19）。淨值和資產頁「整體資產」一樣：期貨權益數＋選的帳戶現金和股票 − 負債。
 *
 * @param maintenanceRatioPct 期貨估算維持率（%）；估算不出來時 null
 * @param maintenanceStatus 估算維持率在哪一段（低於下限、低於基準…）；估算不出來時 null
 * @param hasFuturesEquity 有沒有期貨權益數可用；沒有時淨值少算期貨
 * @param computedAt 算的時間（報價是當時快取的）
 */
data class AssetWidgetSummary(
    val net: Long,
    val total: Long,
    val debt: Long,
    val hasFuturesEquity: Boolean,
    val maintenanceRatioPct: BigDecimal?,
    val maintenanceStatus: MaintenanceStatus?,
    val computedAt: Instant
)

/** 小工具上的文字（純計算，方便測試） */
object AssetWidgetText {

    private const val TEN_THOUSAND = 10_000L

    /** 一萬以上用「萬」到小數一位（182.3 萬）；一萬以下照原數字加千分位 */
    fun money(value: Long): String {
        if (kotlin.math.abs(value) < TEN_THOUSAND) return String.format(Locale.US, "%,d", value)
        val wan = BigDecimal(value).divide(BigDecimal(TEN_THOUSAND), 1, RoundingMode.HALF_UP)
        return String.format(Locale.US, "%,.1f 萬", wan)
    }

    fun ratio(ratioPct: BigDecimal?): String =
        ratioPct?.let { "${it.setScale(1, RoundingMode.HALF_UP).toPlainString()}%" } ?: "算不出來"

    /** 維持率旁邊的短字；正常時空字串 */
    fun statusLabel(status: MaintenanceStatus?): String = when (status) {
        MaintenanceStatus.MUST_TOP_UP -> "低於下限"
        MaintenanceStatus.BELOW_BASE -> "低於基準"
        else -> ""
    }
}
