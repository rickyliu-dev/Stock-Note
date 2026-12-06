package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.HedgeSymbolConfig
import com.example.stock.core.domain.hedge.HedgeSymbolConfigRepository
import com.example.stock.core.domain.hedge.model.SuffixedSymbolConflict
import javax.inject.Inject

/**
 * 使用者選好要保留哪一筆後（雜項 19）：把那筆的勾選與權重存成純代號，這檔其他設定（帶後綴的）全部刪掉。
 */
class ResolveSuffixedSymbolConflictUseCase @Inject constructor(
    private val configRepository: HedgeSymbolConfigRepository
) {

    suspend operator fun invoke(conflict: SuffixedSymbolConflict, keep: HedgeSymbolConfig) {
        require(keep in conflict.options) { "保留的設定不在 ${conflict.code} 的選項裡" }
        configRepository.replaceConfigs(
            removeSymbols = conflict.options.map { it.symbol },
            config = keep.copy(accountId = conflict.accountId, symbol = conflict.code)
        )
    }
}
