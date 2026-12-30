package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.calc.SwingDueCalculator
import com.example.stock.core.domain.swing.model.SwingDueStatus
import com.example.stock.core.domain.swing.model.SwingRecordOwner
import com.example.stock.core.domain.swing.repository.SwingAccountSource
import com.example.stock.core.domain.swing.repository.SwingClock
import com.example.stock.core.domain.swing.repository.SwingRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart

/**
 * 到期詢問對話框用（卡 41）：目前帳戶是波段帳戶時，列出這個帳戶已結束還沒結算的季（由舊到新，規則見 [SwingDueCalculator]）；
 * 不是波段帳戶時是空的。舊紀錄還沒確認是哪個帳戶的時候先不問結算，改請使用者去確認。
 */
class ObserveDueSwingQuartersUseCase @Inject constructor(
    private val repository: SwingRepository,
    private val accountSource: SwingAccountSource,
    private val clock: SwingClock,
    private val assignLegacyRecords: AssignLegacySwingRecordsUseCase
) {
    operator fun invoke(currentAccountId: Long): Flow<SwingDueStatus> = combine(
        repository.observeSettings(),
        repository.observeSettlements(),
        accountSource.observeOpening(currentAccountId)
    ) { settings, settlements, opening ->
        when {
            settings.swingAccountId != currentAccountId -> SwingDueStatus()
            settlements.any { it.accountId == SwingRecordOwner.UNASSIGNED } -> SwingDueStatus(needsLegacyOwner = true)
            else -> SwingDueStatus(SwingDueCalculator.dueQuarters(currentAccountId, settlements, opening, clock.today()))
        }
    }.onStart { assignLegacyRecords.assignIfProven() }
}
