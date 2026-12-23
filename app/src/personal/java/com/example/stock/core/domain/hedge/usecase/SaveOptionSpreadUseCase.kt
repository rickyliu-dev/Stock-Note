package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.OptionRatioStamper
import com.example.stock.core.domain.hedge.calc.OptionSpreadValidator
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.repository.OptionRentConfigRepository
import com.example.stock.core.domain.hedge.repository.OptionSpreadRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 新增或修改一筆收租價差（卡 57），平倉也是修改（填出場日與淨已實現損益）。
 * 這次才記錄的取利、平倉會記下現在設定的分配比例；修改舊的保留當時的比例（2026-12-23）。
 * id = 0 是新增。輸入不合法時丟出 HedgeInputException。
 */
class SaveOptionSpreadUseCase @Inject constructor(
    private val repository: OptionSpreadRepository,
    private val configRepository: OptionRentConfigRepository
) {

    suspend operator fun invoke(spread: OptionSpread): Long {
        val valid = OptionSpreadValidator.validate(spread)
        val previous = if (valid.id == 0L) null else repository.getById(valid.id)
        val stamped = OptionRatioStamper.stamp(valid, previous, configRepository.observe().first())
        return if (stamped.id == 0L) {
            repository.add(stamped)
        } else {
            repository.update(stamped)
            stamped.id
        }
    }
}
