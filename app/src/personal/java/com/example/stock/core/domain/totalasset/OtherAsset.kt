package com.example.stock.core.domain.totalasset

import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/** 其他資產從 [date] 起的金額（元），一直用到下一次改 */
data class OtherAssetValue(
    val date: LocalDate,
    val amount: Long
)

/**
 * 自己新增的其他資產（2026-12-24）：名稱和台幣金額都自己填，例如生活費、加密貨幣、美股；
 * 沒改就每天沿用上次的金額。只算進整體資產的資產合計和淨值，避險的計算都不看它。
 *
 * @param createdOn 在 App 裡新增的那天（當天改金額算更正，見 [SaveOtherAssetUseCase]）
 * @param endDate 從這天起不算（刪除那天）；還在用是 null。刪除後過去的日子照樣算，所以資料留著
 * @param isCash 「這是現金」（例如生活費）：金額變多變少是存入、花掉，都算出入金，不算賺賠。
 *   是項目本身的性質，改勾選時以前的日子也照新的算；每天的合計不受影響
 * @param values 每次改的金額，由舊到新，至少一筆；第一筆的日期就是「從哪天開始算」
 */
data class OtherAsset(
    val id: Long,
    val name: String,
    val createdOn: LocalDate,
    val endDate: LocalDate? = null,
    val isCash: Boolean = false,
    val values: List<OtherAssetValue>
) {
    val startDate: LocalDate get() = values.first().date
    val latest: OtherAssetValue get() = values.last()
    val isActive: Boolean get() = endDate == null

    /** 那天算進整體資產的金額：還沒開始或已經刪除是 0 */
    fun amountOn(date: LocalDate): Long =
        if (endDate != null && date >= endDate) 0L else values.lastOrNull { it.date <= date }?.amount ?: 0L
}

/** 刪掉一個其他資產，從 [date] 起少算的金額（正數）。不是虧損，區間漲跌要加回來 */
data class OtherAssetRemoval(
    val date: LocalDate,
    val amount: Long
)

/** 其他資產的純計算（2026-12-24） */
object OtherAssetCalculator {

    fun amountOn(assets: List<OtherAsset>, date: LocalDate): Long = assets.sumOf { it.amountOn(date) }

    /**
     * 把每天的其他資產補進 App 自動存的紀錄。資料庫的每日紀錄不存這項，每次讀的時候照項目的金額紀錄算，
     * 所以「從哪天開始算」選以前的日子、連過去一起刪，都會直接反映。手動紀錄是自己填的總數，不能再加。
     */
    fun fill(recorded: List<TotalAssetSnapshot>, assets: List<OtherAsset>): List<TotalAssetSnapshot> =
        recorded.map { if (it.manual) it else it.copy(otherAssets = amountOn(assets, it.date)) }

    /** 每個刪掉的項目，刪除那天少掉的金額；刪之前已經改成 0 的沒有少，不列 */
    fun removals(assets: List<OtherAsset>): List<OtherAssetRemoval> = assets.mapNotNull { asset ->
        val end = asset.endDate ?: return@mapNotNull null
        val last = asset.values.lastOrNull { it.date <= end }?.amount ?: 0L
        if (last == 0L) null else OtherAssetRemoval(end, last)
    }

    /** ([after], [until]] 之間因為刪除少算的金額 */
    fun removedBetween(removals: List<OtherAssetRemoval>, after: LocalDate, until: LocalDate): Long =
        removals.filter { it.date > after && it.date <= until }.sumOf { it.amount }

    /**
     * 「扣掉出入金」用：從沒有變成有（開始算的那天、從 0 改成有金額）當成錢放進來，改成 0 當成錢拿走。
     * 例如把加密貨幣賣掉、錢存進有記的帳戶：這裡 −、帳戶入金 +，兩邊抵掉。
     * 勾了「這是現金」的，每次金額變動都算；沒勾的，其他變動是漲跌。
     */
    fun flows(assets: List<OtherAsset>): List<TotalAssetFlow> = assets.flatMap { asset ->
        (listOf(0L) + asset.values.map { it.amount }).zip(asset.values) { before, value ->
            val change = value.amount - before
            val isFlow = asset.isCash || before == 0L || value.amount == 0L
            if (change == 0L || !isFlow) null else TotalAssetFlow(value.date, change, TotalAssetFlowKind.OTHER_ASSET)
        }.filterNotNull()
    }
}

/** 其他資產（2026-12-24），存在避險資料庫，跟著備份 */
interface OtherAssetRepository {

    /** 全部項目，照新增順序；包含已經刪除、但過去還要算的 */
    fun observeAll(): Flow<List<OtherAsset>>

    /** 新增一項，從 [first] 那天開始算 */
    suspend fun add(name: String, isCash: Boolean, createdOn: LocalDate, first: OtherAssetValue)

    /** 改名稱和「這是現金」；[value] 不是 null 時同一次存金額，那天已經有就覆蓋 */
    suspend fun update(id: Long, name: String, isCash: Boolean, value: OtherAssetValue?)

    /** 從 [date] 起不算，過去的日子不動 */
    suspend fun stopCounting(id: Long, date: LocalDate)

    /** 連過去的金額一起刪掉，像沒加過一樣 */
    suspend fun deleteWithHistory(id: Long)
}
