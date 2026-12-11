package com.example.stock.core.domain.hedge.model

/** 卡 55：兩次再平衡之間的買進合計與賣出合計（元，四捨五入到元；賣出含減資退回的現金） */
data class PeriodTrades(
    val bought: Long,
    val sold: Long
)
