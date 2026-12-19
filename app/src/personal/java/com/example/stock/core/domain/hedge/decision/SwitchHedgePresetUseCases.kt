package com.example.stock.core.domain.hedge.decision

import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.HedgeRatioPresetRepository
import com.example.stock.core.domain.hedge.repository.HedgeRulesRepository
import com.example.stock.core.domain.hedge.repository.HedgeWithdrawPresetRepository
import com.example.stock.core.domain.hedge.usecase.ApplyHedgeRatioPresetUseCase
import com.example.stock.core.domain.hedge.usecase.ApplyHedgeWithdrawPresetUseCase
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * 切換空單比例預設組，並記一筆決策紀錄（2026-12-19）。
 * 切換本身照 [ApplyHedgeRatioPresetUseCase]；已經是這一組時什麼都不做，也不記。
 * 讀不到當時的維持率、避險比例不擋切換，紀錄裡那兩格留空。
 */
class SwitchHedgeRatioPresetUseCase @Inject constructor(
    private val applyPreset: ApplyHedgeRatioPresetUseCase,
    private val presetRepository: HedgeRatioPresetRepository,
    private val rulesRepository: HedgeRulesRepository,
    private val logRepository: HedgeDecisionLogRepository,
    private val contextSource: HedgeDecisionContextSource,
    private val clock: HedgeClock
) {

    /**
     * @return 新紀錄的 id；已經是這一組時 null
     * @throws com.example.stock.core.domain.hedge.model.HedgeInputException 這一組已經被刪掉
     */
    suspend operator fun invoke(presetId: Long, reason: String = ""): Long? {
        val before = rulesRepository.observe().first()
        if (before.selectedRatioPresetId == presetId) return null
        val fromName = before.selectedRatioPresetId?.let { presetRepository.getById(it)?.name }
        val context = readContext(contextSource)
        applyPreset(presetId)
        // applyPreset 找不到這一組時已經丟例外，這裡一定有
        val to = presetRepository.getById(presetId) ?: return null
        return logRepository.insert(
            HedgeDecisionLog(
                date = clock.today(),
                createdAt = clock.now(),
                kind = HedgeDecisionKind.RATIO,
                fromPresetId = before.selectedRatioPresetId,
                fromName = fromName,
                fromSummary = HedgeDecisionText.ratioSummary(before),
                toPresetId = to.id,
                toName = to.name,
                toSummary = HedgeDecisionText.ratioSummary(to.lowerBandBp, to.targetBp, to.upperBandBp),
                reason = HedgeDecisionText.normalizeReason(reason),
                maintenancePctTimes100 = context.maintenancePctTimes100,
                hedgeRatioBp = context.hedgeRatioBp
            )
        )
    }
}

/** 切換出金門檻預設組，並記一筆決策紀錄（2026-12-19），規則同 [SwitchHedgeRatioPresetUseCase] */
class SwitchHedgeWithdrawPresetUseCase @Inject constructor(
    private val applyPreset: ApplyHedgeWithdrawPresetUseCase,
    private val presetRepository: HedgeWithdrawPresetRepository,
    private val rulesRepository: HedgeRulesRepository,
    private val logRepository: HedgeDecisionLogRepository,
    private val contextSource: HedgeDecisionContextSource,
    private val clock: HedgeClock
) {

    suspend operator fun invoke(presetId: Long, reason: String = ""): Long? {
        val before = rulesRepository.observe().first()
        if (before.selectedWithdrawPresetId == presetId) return null
        val fromName = before.selectedWithdrawPresetId?.let { presetRepository.getById(it)?.name }
        val context = readContext(contextSource)
        applyPreset(presetId)
        val to = presetRepository.getById(presetId) ?: return null
        return logRepository.insert(
            HedgeDecisionLog(
                date = clock.today(),
                createdAt = clock.now(),
                kind = HedgeDecisionKind.WITHDRAW,
                fromPresetId = before.selectedWithdrawPresetId,
                fromName = fromName,
                fromSummary = HedgeDecisionText.withdrawSummary(before),
                toPresetId = to.id,
                toName = to.name,
                toSummary = HedgeDecisionText.withdrawSummary(
                    to.maintenanceFloorPct,
                    to.maintenanceBasePct,
                    to.withdrawTriggerPct
                ),
                reason = HedgeDecisionText.normalizeReason(reason),
                maintenancePctTimes100 = context.maintenancePctTimes100,
                hedgeRatioBp = context.hedgeRatioBp
            )
        )
    }
}

/** 紀錄頁：補或改原因 */
class UpdateHedgeDecisionReasonUseCase @Inject constructor(
    private val logRepository: HedgeDecisionLogRepository
) {
    suspend operator fun invoke(id: Long, reason: String) {
        logRepository.updateReason(id, HedgeDecisionText.normalizeReason(reason))
    }
}

/** 紀錄頁：刪掉一筆（只刪紀錄，規則參數不動） */
class DeleteHedgeDecisionLogUseCase @Inject constructor(
    private val logRepository: HedgeDecisionLogRepository
) {
    suspend operator fun invoke(id: Long) {
        logRepository.delete(id)
    }
}

private suspend fun readContext(source: HedgeDecisionContextSource): HedgeDecisionContext =
    try {
        source.current()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        HedgeDecisionContext()
    }
