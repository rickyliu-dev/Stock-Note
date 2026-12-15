package com.example.stock.core.data.hedge

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.stock.core.domain.hedge.model.TaiexIndexReading
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.TaiexIndexRepository
import java.io.IOException
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 加權指數（避險頁改版，2026-12-15）：證交所 MIS 公開即時行情，不需要登入或 key。資料來源：臺灣證券交易所。
 * 最新一筆存在核心的 user_settings DataStore，不升避險資料庫版本。抓不到時回說明文字，不影響其他報價更新。
 */
@Singleton
class TaiexIndexRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val client: OkHttpClient,
    private val clock: HedgeClock
) : TaiexIndexRepository {

    override val reading: Flow<TaiexIndexReading?> = dataStore.data.map { prefs ->
        val value = prefs[VALUE]?.toBigDecimalOrNull() ?: return@map null
        TaiexIndexReading(
            value = value,
            fetchedAt = Instant.fromEpochMilliseconds(prefs[FETCHED_AT] ?: 0L),
            manual = prefs[MANUAL] ?: false,
            quoteTime = prefs[QUOTE_TIME],
            isPreviousClose = prefs[PREVIOUS_CLOSE] ?: false
        )
    }

    override suspend fun refresh(minAgeSeconds: Long): String? {
        if (minAgeSeconds > 0L) {
            val last = reading.first()
            if (last != null && !last.manual && (clock.now() - last.fetchedAt).inWholeSeconds < minAgeSeconds) return null
        }
        return try {
            val parsed = TaiexIndexParser.parse(get())
            dataStore.edit {
                it[VALUE] = parsed.value.toPlainString()
                it[FETCHED_AT] = clock.now().toEpochMilliseconds()
                it[MANUAL] = false
                if (parsed.quoteTime != null) it[QUOTE_TIME] = parsed.quoteTime else it.remove(QUOTE_TIME)
                it[PREVIOUS_CLOSE] = parsed.isPreviousClose
            }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            "抓不到加權指數（${e.message}），可以手動輸入。"
        } catch (e: IllegalArgumentException) {
            "加權指數的資料格式不符（${e.message}），可以手動輸入。"
        }
    }

    override suspend fun setManual(value: BigDecimal) {
        dataStore.edit {
            it[VALUE] = value.toPlainString()
            it[FETCHED_AT] = clock.now().toEpochMilliseconds()
            it[MANUAL] = true
            it.remove(QUOTE_TIME)
            it[PREVIOUS_CLOSE] = false
        }
    }

    private suspend fun get(): String = withContext(Dispatchers.IO) {
        val url = URL.toHttpUrl().newBuilder()
            .addQueryParameter("ex_ch", "tse_t00.tw")
            .addQueryParameter("json", "1")
            .addQueryParameter("delay", "0")
            // 避免中途的快取回舊資料
            .addQueryParameter("_", clock.now().toEpochMilliseconds().toString())
            .build()
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            response.body?.string() ?: throw IOException("沒有回應內容")
        }
    }

    private companion object {
        const val URL = "https://mis.twse.com.tw/stock/api/getStockInfo.jsp"
        val VALUE = stringPreferencesKey("taiex_index_value")
        val FETCHED_AT = longPreferencesKey("taiex_index_fetched_at")
        val MANUAL = booleanPreferencesKey("taiex_index_manual")
        val QUOTE_TIME = stringPreferencesKey("taiex_index_quote_time")
        val PREVIOUS_CLOSE = booleanPreferencesKey("taiex_index_previous_close")
    }
}
