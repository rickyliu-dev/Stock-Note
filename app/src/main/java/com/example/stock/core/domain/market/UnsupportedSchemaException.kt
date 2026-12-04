package com.example.stock.core.domain.market

/** 後端資料格式的版本不是這版 App 認得的，要等 App 更新 */
class UnsupportedSchemaException(schema: Int) : Exception("不支援的市場資料版本：$schema")
