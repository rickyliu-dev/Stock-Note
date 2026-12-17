package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.HedgeRatioValidator
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.HedgeRatioPreset
import com.example.stock.core.domain.hedge.repository.HedgeRatioPresetRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** 新增、改名空單比例預設組（在規則參數頁操作） */
class SaveHedgeRatioPresetUseCase @Inject constructor(
    private val presetRepository: HedgeRatioPresetRepository
) {

    /**
     * 用三個比例新增一組。不會自動切換過去，由呼叫端決定要不要選它。
     * @return 新那一組的 id
     * @throws HedgeInputException 名稱空白、太長、重複，或三個比例大小關係不對
     */
    suspend fun add(name: String, lowerBandBp: Long, targetBp: Long, upperBandBp: Long): Long {
        val trimmed = validName(name, excludeId = null)
        HedgeRatioValidator.validate(lowerBandBp, targetBp, upperBandBp)
        return presetRepository.insert(
            HedgeRatioPreset(name = trimmed, lowerBandBp = lowerBandBp, targetBp = targetBp, upperBandBp = upperBandBp)
        )
    }

    /** @throws HedgeInputException 名稱空白、太長、重複，或這一組已經被刪掉 */
    suspend fun rename(id: Long, name: String) {
        val preset = presetRepository.getById(id) ?: throw HedgeInputException("找不到這一組，可能已經刪掉了")
        presetRepository.update(preset.copy(name = validName(name, excludeId = id)))
    }

    private suspend fun validName(name: String, excludeId: Long?): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) throw HedgeInputException("請輸入名稱")
        if (trimmed.length > HedgeRatioPreset.NAME_MAX_LENGTH) {
            throw HedgeInputException("名稱最多 ${HedgeRatioPreset.NAME_MAX_LENGTH} 個字")
        }
        val duplicated = presetRepository.observeAll().first().any { it.id != excludeId && it.name == trimmed }
        if (duplicated) throw HedgeInputException("已經有叫「$trimmed」的一組")
        return trimmed
    }
}
