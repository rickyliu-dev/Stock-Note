package com.example.stock.core.data.report

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.stock.R
import com.example.stock.core.domain.totalasset.report.MonthlyAssetReport
import com.example.stock.core.domain.totalasset.report.MonthlyReportLinks
import com.example.stock.core.domain.totalasset.report.MonthlyReportNotifier
import com.example.stock.core.domain.totalasset.report.MonthlyReportText
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 推月報通知（2026-12-19）。點通知打開 App 的月報頁（深層連結 [MonthlyReportLinks]，路由在 AssetFeatureEntry）。
 * 只有 personal 有這個通知頻道。
 */
@Singleton
class MonthlyReportNotifierImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : MonthlyReportNotifier {

    override fun canNotify(): Boolean {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission") // canNotify() 已經檢查過權限
    override fun notify(report: MonthlyAssetReport) {
        if (!canNotify()) return
        ensureChannel()
        val body = MonthlyReportText.body(report)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_monthly_report)
            .setContentTitle(MonthlyReportText.title(report))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openReportIntent(report))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(CHANNEL_ID, "每月資產月報", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "每月 1 號以後推上個月的淨值、負債和收租變化"
        }
        manager.createNotificationChannel(channel)
    }

    /**
     * 打開 App 並導到那個月的月報。用啟動 App 的 Intent 加上深層連結網址：Navigation 開畫面時會自己處理。
     * CLEAR_TASK：App 已經開著時重新開一次，才會走到深層連結（MainActivity 沒有處理 onNewIntent）。
     */
    private fun openReportIntent(report: MonthlyAssetReport): PendingIntent? {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        val intent = Intent(launch).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(MonthlyReportLinks.forMonth(report.month))
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CHANNEL_ID = "monthly_asset_report"
        private const val NOTIFICATION_ID = 41201
        private const val REQUEST_CODE = 41201
    }
}
