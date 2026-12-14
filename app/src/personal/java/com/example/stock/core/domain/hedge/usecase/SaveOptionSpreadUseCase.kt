package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.OptionSpreadValidator
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.repository.OptionSpreadRepository
import javax.inject.Inject

/**
 * 新增或修改一筆收租價差（卡 57），平倉也是修改（填出場日與淨已實現損益）。
 * id = 0 是新增。輸入不合法時丟出 HedgeInputException。
 */
class SaveOptionSpreadUseCase @Inject constructor(
    private val repository: OptionSpreadRepository
) {

    suspend operator fun invoke(spread: OptionSpread): Long {
        val valid = OptionSpreadValidator.validate(spread)
        return if (valid.id == 0L) {
            repository.add(valid)
        } else {
            repository.update(valid)
            valid.id
        }
    }
}
