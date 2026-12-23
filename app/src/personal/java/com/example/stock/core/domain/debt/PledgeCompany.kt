package com.example.stock.core.domain.debt

import kotlinx.coroutines.flow.Flow

/** 一家質押公司的維持率怎麼算（2026-12-23） */
enum class PledgeRatioMode(val label: String) {
    /** 整家一起算：全部質押股票市值 ÷ 全部借款 */
    COMBINED("整合"),

    /** 每一筆各自算 */
    SEPARATE("單筆")
}

/**
 * 質押公司（2026-12-23）：先有公司，再在下面記質押（[DebtRecord.pledgeCompanyId]）。
 *
 * @param defaultRatePpm 預設年利率（ppm，選填）：只在新增質押時先帶入，之後改這裡不會動到已經記好的質押
 */
data class PledgeCompany(
    val id: Long = 0L,
    val name: String,
    val ratioMode: PledgeRatioMode = PledgeRatioMode.COMBINED,
    val defaultRatePpm: Long? = null
) {
    companion object {
        /** 名稱重複的判斷：不看空白（含全形）和英文大小寫，「元大 證金」和「元大證金」是同一家 */
        fun keyOf(name: String): String = name.filterNot { it.isWhitespace() }.lowercase()
    }
}

interface PledgeCompanyRepository {

    /** 全部質押公司，照新增順序 */
    fun observeAll(): Flow<List<PledgeCompany>>

    /** id 是 0 時新增，否則修改；回傳 id */
    suspend fun save(company: PledgeCompany): Long

    /** 下面沒有質押才刪；還有質押時不刪，回傳 false */
    suspend fun deleteIfEmpty(id: Long): Boolean
}
