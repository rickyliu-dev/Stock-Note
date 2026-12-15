package com.example.stock.core.domain.hedge.model

/** 指數碰到哪一腳了（避險頁改版，2026-12-15） */
enum class OptionIndexZone {
    /** 還沒碰到賣方履約價 */
    SAFE,

    /** 碰到或超過賣方履約價（Bear Call：可以取利），還沒碰到買方 */
    SELL_TOUCHED,

    /** 碰到或超過買方履約價：考慮提前平倉 */
    BUY_TOUCHED
}

/**
 * 加權指數離一組價差兩腳各還幾點（四捨五入到整數點）。
 * 正數 = 還沒碰到；0 或負數 = 已碰到，負多少就是超過幾點。
 * Bear Call 看指數往上（SC、BC），Bull Put 看指數往下（SP、BP）。
 */
data class OptionIndexDistance(
    val toSell: Long,
    val toBuy: Long,
    val zone: OptionIndexZone
)
