package com.example.stock.core.domain.totalasset

import com.example.stock.core.domain.hedge.model.HedgeInputException
import kotlinx.datetime.LocalDate

/**
 * 自己填的整體資產紀錄（2026-12-22）：在區間漲跌右上「＋」填，一天一筆，可以補以前的、也可以填今天
 * （例如每個月最後一個星期六照自己的表記一次）。
 * 只填資產合計和負債（質押＋貸款），淨值 = 資產合計 − 負債；不拆期貨、現金、股票。
 * App 每天自動存的紀錄不會蓋掉它；同一天兩邊都有時，圖和淨值目標用這筆。
 *
 * @param total 資產合計（元，不扣負債）；自己填的總數已經包含全部資產，其他資產不會再加上去
 * @param debt 負債合計（元），沒有負債填 0；null = 沒填（2026-12-24），用負債紀錄推回那天的剩餘
 *   （[TotalAssetCalculator.fillMissingDebt]，和 v26 以前的自動紀錄同一個做法）
 */
data class TotalAssetManualEntry(
    val date: LocalDate,
    val total: Long,
    val debt: Long?
) {
    /** 放進圖裡用的點：資產合計整筆放 stockValue，標成手動 */
    fun toSnapshot(): TotalAssetSnapshot = TotalAssetSnapshot(
        date = date,
        futuresEquity = 0L,
        cash = 0L,
        stockValue = total,
        hasFuturesEquity = true,
        debt = debt,
        manual = true
    )
}

/** 整體資產紀錄的合併與手動紀錄的檢查（2026-12-22），純 Kotlin */
object TotalAssetHistory {

    /** 資產合計、負債最多 1,000 億，避免多打好幾個 0 */
    const val MAX_AMOUNT = 100_000_000_000L

    /**
     * App 自動存的紀錄＋手動補的紀錄，由舊到新；同一天兩邊都有時用手動那筆（手動不會被自動蓋掉）。
     */
    fun merge(recorded: List<TotalAssetSnapshot>, manual: List<TotalAssetManualEntry>): List<TotalAssetSnapshot> {
        val manualDates = manual.map { it.date }.toSet()
        return (recorded.filter { it.date !in manualDates } + manual.map { it.toSnapshot() })
            .sortedBy { it.date }
    }

    /**
     * 檢查手動紀錄：日期不能在今天之後，金額不能是負的。
     * 不合理時丟 [HedgeInputException]，訊息可以直接顯示。
     */
    /** 歷史清單（右上時鐘）只顯示哪種紀錄；手動和自動同一天都有時，手動清單和全部清單都只列手動那筆 */
    fun filter(history: List<TotalAssetSnapshot>, filter: TotalAssetHistoryFilter): List<TotalAssetSnapshot> =
        when (filter) {
            TotalAssetHistoryFilter.ALL -> history
            TotalAssetHistoryFilter.AUTO -> history.filter { !it.manual }
            TotalAssetHistoryFilter.MANUAL -> history.filter { it.manual }
        }

    fun validate(entry: TotalAssetManualEntry, today: LocalDate) {
        if (entry.date > today) throw HedgeInputException("不能記今天以後的日期")
        if (entry.total < 0L) throw HedgeInputException("資產合計不能是負的")
        if (entry.debt != null && entry.debt < 0L) throw HedgeInputException("負債不能是負的")
        if (entry.total > MAX_AMOUNT || (entry.debt ?: 0L) > MAX_AMOUNT) throw HedgeInputException("金額太大，請確認有沒有多打 0")
    }
}

/** 歷史清單的篩選（2026-12-22）：預設全部，記住上次選的 */
enum class TotalAssetHistoryFilter(val label: String) {
    ALL("全部"),
    AUTO("自動"),
    MANUAL("手動")
}
