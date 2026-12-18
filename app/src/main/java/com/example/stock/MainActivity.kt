package com.example.stock

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.ui.theme.AppThemed
import com.example.stock.feature.setting.theme.AppThemeViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    // 主題顏色掛在 Activity 上，整個 App 共用一份（2026-12-18 從避險搬到主設定）
    private val themeViewModel: AppThemeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val theme by themeViewModel.theme.collectAsStateWithLifecycle()
            // 第一次讀取前不畫，避免先閃一下預設色
            theme?.let { current -> AppThemed(current) { MainNavGraph() } }
        }
    }
}
