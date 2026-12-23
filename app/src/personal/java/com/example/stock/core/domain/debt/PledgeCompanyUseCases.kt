package com.example.stock.core.domain.debt

import com.example.stock.core.domain.alert.MaintenanceAlertPreferences
import com.example.stock.core.domain.hedge.model.HedgeInputException
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 新增或修改一家質押公司（2026-12-23）；不合理時丟 HedgeInputException，訊息直接顯示在對話框。
 * 換維持率算法時清掉這家每一筆上一次的通知狀態，下次檢查時已經低於提醒線就重新通知一次。
 *
 * @return 存好的公司（含 id）
 */
class SavePledgeCompanyUseCase @Inject constructor(
    private val companyRepository: PledgeCompanyRepository,
    private val debtRepository: DebtRepository,
    private val alertPreferences: MaintenanceAlertPreferences
) {
    suspend operator fun invoke(company: PledgeCompany): PledgeCompany {
        val name = company.name.trim()
        if (name.isEmpty()) throw HedgeInputException("請填公司名稱")
        if (company.defaultRatePpm != null && company.defaultRatePpm !in 0L..DebtValidator.MAX_RATE_PPM) {
            throw HedgeInputException("預設年利率要在 0% 到 100% 之間")
        }
        val existing = companyRepository.observeAll().first()
        existing.firstOrNull { it.id != company.id && PledgeCompany.keyOf(it.name) == PledgeCompany.keyOf(name) }?.let {
            throw HedgeInputException("已經有「${it.name}」這家公司了")
        }
        val normalized = company.copy(name = name)
        val saved = normalized.copy(id = companyRepository.save(normalized))
        val previous = existing.firstOrNull { it.id == saved.id }
        if (previous != null && previous.ratioMode != saved.ratioMode) {
            ignoringFailure {
                val ids = debtRepository.observeAll().first().filter { it.pledgeCompanyId == saved.id }.map { it.id }
                alertPreferences.clearPledgeLevels(ids.toSet())
            }
        }
        return saved
    }
}

/** 刪除一家質押公司（2026-12-23）：下面還有質押時不能刪，借款紀錄不會跟著不見 */
class DeletePledgeCompanyUseCase @Inject constructor(
    private val companyRepository: PledgeCompanyRepository
) {
    suspend operator fun invoke(id: Long) {
        if (!companyRepository.deleteIfEmpty(id)) {
            throw HedgeInputException("這家還有質押紀錄，先把質押刪掉或改到別家，才能刪公司")
        }
    }
}
