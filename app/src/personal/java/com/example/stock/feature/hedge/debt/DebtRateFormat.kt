package com.example.stock.feature.hedge.debt

import com.example.stock.feature.hedge.common.HedgeFormat

/** 負債的年利率顯示（2026-12-22，ppm）：7750 → 「0.775%」，24000 → 「2.4%」 */
internal fun ratePercent(ppm: Long): String = "${HedgeFormat.ppmAsPercent(ppm)}%"
