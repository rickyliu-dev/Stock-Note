package com.example.stock.core.ui.component

import androidx.compose.runtime.saveable.Saver
import kotlinx.datetime.LocalDate
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 讓 rememberSaveable 存得了日期（2026-12-23）：`rememberSaveable(stateSaver = LocalDateSaver) { mutableStateOf(today) }`。
 * 字串、布林、數字、enum 不用 Saver，直接 rememberSaveable 就好。
 */
val LocalDateSaver: Saver<LocalDate, String> = Saver(
    save = { it.toString() },
    restore = { LocalDate.parse(it) }
)

/** 讓 rememberSaveable 存得了整個表單（2026-12-23）；表單要標 @Serializable */
inline fun <reified T> jsonSaver(): Saver<T, String> = Saver(
    save = { Json.encodeToString(it) },
    restore = { Json.decodeFromString<T>(it) }
)
