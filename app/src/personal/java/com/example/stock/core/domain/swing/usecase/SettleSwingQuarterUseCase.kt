package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.calc.SwingSettlementBuilder
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingSettlementCommand
import com.example.stock.core.domain.swing.model.SwingWithdrawalMark
import com.example.stock.core.domain.swing.repository.SwingAccountSource
import com.example.stock.core.domain.swing.repository.SwingClock
import com.example.stock.core.domain.swing.repository.SwingRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * 完成一季的結算（卡 41）：存凍結值與分配明細；要記錄提領且 M > 0 時，
 * 在核心新增一筆出金（日期＝今天）並標記成這一季的分紅提領。
 *
 * 兩個資料庫無法放在同一個 transaction：先存結算，再記出金；記出金失敗時把結算刪掉並丟出原本的錯誤，
 * 不留下「已結算但沒有出金」的狀態。
 */
class SettleSwingQuarterUseCase @Inject constructor(
    private val repository: SwingRepository,
    private val accountSource: SwingAccountSource,
    private val clock: SwingClock
) {

    /** @throws SwingInputException 輸入不合法、不是可以結算的季，或要記錄提領但沒選波段帳戶 */
    suspend operator fun invoke(command: SwingSettlementCommand) {
        val today = clock.today()
        SwingSettlementRules.requireSettlable(command.quarter, repository.observeSettlements().first(), today)
        val settlement = SwingSettlementBuilder.build(command, repository.observeBuckets().first(), today)
        val withdrawal = command.recordWithdrawal && command.input.withdrawn > 0L
        val accountId = repository.observeSettings().first().swingAccountId
        if (withdrawal && accountId == null) throw SwingInputException("請先在設定選擇波段帳戶")

        repository.saveSettlement(settlement)
        if (!withdrawal || accountId == null) return
        try {
            val transactionId = accountSource.addWithdrawal(
                accountId = accountId,
                date = today,
                amount = command.input.withdrawn,
                note = "${command.quarter} 分紅提領"
            )
            repository.addWithdrawalMark(SwingWithdrawalMark(transactionId, command.quarter))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            repository.deleteSettlement(command.quarter)
            throw e
        }
    }
}
