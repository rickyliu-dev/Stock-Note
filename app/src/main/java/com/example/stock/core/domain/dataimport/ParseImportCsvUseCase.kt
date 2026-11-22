package com.example.stock.core.domain.dataimport

import javax.inject.Inject

/** 依目前的台股設定解析匯入用的 CSV 文字（卡 2a） */
class ParseImportCsvUseCase @Inject constructor(
    private val estimatorFactory: ImportFeeEstimatorFactory
) {
    suspend operator fun invoke(text: String): List<ImportedRow> =
        ImportCsvParser.parse(text, estimatorFactory.current())
}
