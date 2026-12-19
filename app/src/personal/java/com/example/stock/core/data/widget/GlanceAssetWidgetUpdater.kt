package com.example.stock.core.data.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.updateAll
import com.example.stock.core.domain.widget.AssetWidgetUpdater
import com.example.stock.feature.widget.NetWorthWidget
import com.example.stock.feature.widget.NetWorthWidgetReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** 用 Glance 重畫桌面小工具（2026-12-19） */
@Singleton
class GlanceAssetWidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context
) : AssetWidgetUpdater {

    override fun hasWidgets(): Boolean =
        AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, NetWorthWidgetReceiver::class.java))
            .isNotEmpty()

    override suspend fun updateAll() {
        if (hasWidgets()) NetWorthWidget().updateAll(context)
    }
}
