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

    /** @throws SwingInputException 輸入不合法、不是可以結算的季，或沒選波段帳戶、選的帳戶已經換了 */
    suspend operator fun invoke(command: SwingSettlementCommand) {
        val today = clock.today()
        val accountId = repository.observeSettings().first().swingAccountId
            ?: throw SwingInputException("請先在設定選擇波段帳戶")
        if (accountId != command.accountId) throw SwingInputException("波段帳戶已經換了，請重新打開這一頁")
        SwingSettlementRules.requireSettlable(
            accountId,
            command.quarter,
            repository.observeSettlements().first(),
            accountSource.observeOpening(accountId).first(),
            today
        )
        val settlement = SwingSettlementBuilder.build(command, repository.observeBuckets().first(), today)
        val withdrawal = command.recordWithdrawal && command.input.withdrawn > 0L

        repository.saveSettlement(settlement)
        if (!withdrawal) return
        try {
            val transactionId = accountSource.addWithdrawal(
                accountId = accountId,
                date = today,
                amount = command.input.withdrawn,
                note = "${command.quarter} 分紅提領"
            )
            repository.addWithdrawalMark(SwingWithdrawalMark(transactionId, accountId, command.quarter))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            repository.deleteSettlement(accountId, command.quarter)
            throw e
        }
    }
}
