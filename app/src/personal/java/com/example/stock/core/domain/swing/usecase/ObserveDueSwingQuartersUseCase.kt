package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.calc.SwingQuarterCalendar
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.repository.SwingClock
import com.example.stock.core.domain.swing.repository.SwingRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * 到期詢問對話框用（卡 41）：目前帳戶是波段帳戶時，列出已結束還沒結算的季（由舊到新）；
 * 不是波段帳戶，或還沒有任何結算紀錄時是空清單。
 */
class ObserveDueSwingQuartersUseCase @Inject constructor(
    private val repository: SwingRepository,
    private val clock: SwingClock
) {

    operator fun invoke(currentAccountId: Long): Flow<List<SwingQuarter>> = combine(
        repository.observeSettings(),
        repository.observeSettlements()
    ) { settings, settlements ->
        if (settings.swingAccountId != currentAccountId) emptyList()
        else SwingQuarterCalendar.dueQuarters(settlements.lastOrNull()?.quarter, clock.today())
    }
}
