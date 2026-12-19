package com.example.stock.feature.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.example.stock.core.data.alert.MaintenanceAlertStartupHook
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * 桌面小工具的 receiver（2026-12-19，宣告在 personal 的 AndroidManifest）。
 * 放上第一個、拿掉最後一個小工具時重新排背景更新：通知和小工具都沒有時就不在背景抓報價。
 */
class NetWorthWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = NetWorthWidget()

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ReceiverEntryPoint {
        fun scheduling(): MaintenanceAlertStartupHook
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        reschedule(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        reschedule(context)
    }

    private fun reschedule(context: Context) {
        EntryPointAccessors.fromApplication(context.applicationContext, ReceiverEntryPoint::class.java)
            .scheduling()
            .onAppStart()
    }
}
