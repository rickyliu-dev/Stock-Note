package com.example.stock.core.data.hedge

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.stock.core.domain.debt.PledgeCompany
import com.example.stock.core.domain.debt.PledgeCompanyRepository
import com.example.stock.core.domain.debt.PledgeRatioMode
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 質押公司（2026-12-23）：存在避險資料庫，跟著雲端備份 */
@Singleton
class PledgeCompanyRepositoryImpl @Inject constructor(
    private val dao: DebtDao,
    private val dataStore: DataStore<Preferences>
) : PledgeCompanyRepository {

    private val importLock = Mutex()

    override fun observeAll(): Flow<List<PledgeCompany>> = flow {
        importOldRatioModes()
        emitAll(dao.observeAllCompanies().map { companies -> companies.map { it.toDomain() } })
    }

    override suspend fun save(company: PledgeCompany): Long {
        val entity = company.toEntity()
        if (entity.id == 0L) return dao.insertCompany(entity)
        dao.updateCompany(entity)
        return entity.id
    }

    override suspend fun deleteIfEmpty(id: Long): Boolean = dao.deleteCompanyIfEmpty(id) > 0

    /**
     * v34 時「單筆」選在手機設定（DataStore）裡，用公司名稱記；第一次讀公司前搬進資料庫，搬完就刪掉舊設定。
     * 搬失敗時照樣給公司清單，下次讀再搬。
     */
    private suspend fun importOldRatioModes() = importLock.withLock {
        try {
            val oldKeys = dataStore.data.first()[OLD_SEPARATE_COMPANIES] ?: return@withLock
            val ids = separateCompanyIds(dao.observeAllCompanies().first().map { it.toDomain() }, oldKeys)
            if (ids.isNotEmpty()) dao.setCompaniesSeparate(ids)
            dataStore.edit { it.remove(OLD_SEPARATE_COMPANIES) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("PledgeCompany", "搬舊的單筆設定失敗", e)
        }
    }

    private companion object {
        val OLD_SEPARATE_COMPANIES = stringSetPreferencesKey("pledge_ratio_separate_companies")
    }
}

/** 舊設定（[PledgeCompany.keyOf] 的集合）裡選了「單筆」的是哪幾家 */
internal fun separateCompanyIds(companies: List<PledgeCompany>, oldKeys: Set<String>): List<Long> =
    companies.filter { PledgeCompany.keyOf(it.name) in oldKeys }.map { it.id }

private fun PledgeCompanyEntity.toDomain() = PledgeCompany(
    id = id,
    name = name,
    // 看不懂的算法當單筆（不會發生，保險用）：每一筆都會各自提醒
    ratioMode = PledgeRatioMode.entries.firstOrNull { it.name == ratioMode } ?: PledgeRatioMode.SEPARATE,
    defaultRatePpm = defaultRatePpm
)

private fun PledgeCompany.toEntity() = PledgeCompanyEntity(
    id = id,
    name = name,
    ratioMode = ratioMode.name,
    defaultRatePpm = defaultRatePpm
)
