package com.example.stock.feature.widget

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.stock.MainActivity
import com.example.stock.core.domain.hedge.model.MaintenanceStatus
import com.example.stock.core.domain.widget.AssetWidgetSummary
import com.example.stock.core.domain.widget.AssetWidgetText
import com.example.stock.core.domain.widget.GetAssetWidgetSummaryUseCase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * 桌面小工具（2026-12-19，只有 personal）：淨值、期貨估算維持率、更新時間。點一下打開 App。
 * 數字用快取的報價算；維持率通知或小工具在時，背景每 30 分鐘（交易時段）更新報價後會重畫，首頁更新後也會重畫。
 */
class NetWorthWidget : GlanceAppWidget() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WidgetEntryPoint {
        fun summary(): GetAssetWidgetSummaryUseCase
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val summary = try {
            EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)
                .summary()
                .invoke()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("NetWorthWidget", "小工具算數字失敗", e)
            null
        }
        provideContent {
            GlanceTheme { WidgetContent(summary) }
        }
    }
}

@Composable
private fun WidgetContent(summary: AssetWidgetSummary?) {
    val primaryText = TextStyle(color = GlanceTheme.colors.onSurface)
    val secondaryText = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp)
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(16.dp)
            .padding(12.dp)
            .clickable(actionStartActivity<MainActivity>())
    ) {
        Text("淨值", style = secondaryText)
        if (summary == null) {
            Text("打開 App 後會顯示", style = primaryText)
            return@Column
        }
        Text(
            AssetWidgetText.money(summary.net),
            style = primaryText.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold)
        )
        if (!summary.hasFuturesEquity) Text("沒有期貨權益數，少算期貨", style = secondaryText)
        Spacer(GlanceModifier.height(6.dp))
        val label = AssetWidgetText.statusLabel(summary.maintenanceStatus)
        val ratioColor = when (summary.maintenanceStatus) {
            MaintenanceStatus.MUST_TOP_UP -> GlanceTheme.colors.error
            else -> GlanceTheme.colors.onSurface
        }
        Text("期貨估算維持率", style = secondaryText)
        Text(
            AssetWidgetText.ratio(summary.maintenanceRatioPct) + if (label.isEmpty()) "" else "（$label）",
            style = primaryText.copy(color = ratioColor, fontSize = 18.sp, fontWeight = FontWeight.Medium)
        )
        Spacer(GlanceModifier.height(4.dp))
        val time = summary.computedAt.toLocalDateTime(TimeZone.currentSystemDefault()).time
        Text(
            "%02d:%02d 更新".format(time.hour, time.minute),
            style = secondaryText
        )
    }
}
