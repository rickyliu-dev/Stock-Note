package com.example.stock.core.domain.hedge.model

/** 期貨部位方向：SHORT 空單（避險用）、LONG 多單（鎖利用，會抵掉空方曝險） */
enum class FuturesSide {
    SHORT,
    LONG
}
