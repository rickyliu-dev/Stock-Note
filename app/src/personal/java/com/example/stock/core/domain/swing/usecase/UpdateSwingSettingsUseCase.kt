package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.calc.SwingInputValidator
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingSettings
import com.example.stock.core.domain.swing.repository.SwingAccountSource
import com.example.stock.core.domain.swing.repository.SwingRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** 儲存季結算設定（卡 41）：波段帳戶要是新台幣、有開現金管理；兩個比例在 0% ～ 100% */
class UpdateSwingSettingsUseCase @Inject constructor(
    private val repository: SwingRepository,
    private val accountSource: SwingAccountSource
) {

    /** @throws SwingInputException 帳戶不存在或不能當波段帳戶、比例超出範圍 */
    suspend operator fun invoke(settings: SwingSettings) {
        settings.swingAccountId?.let { id ->
            val account = accountSource.observeAccounts().first().firstOrNull { it.id == id }
                ?: throw SwingInputException("找不到這個帳戶")
            if (!account.canBeSwingAccount) throw SwingInputException("波段帳戶必須是新台幣、有開現金管理的帳戶")
        }
        SwingInputValidator.validateRatios(settings.profitShareBp, settings.cashCapBp)
        repository.saveSettings(settings)
    }
}
