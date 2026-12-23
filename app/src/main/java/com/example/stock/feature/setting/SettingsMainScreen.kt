package com.example.stock.feature.setting

import android.content.ClipData
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.BuildConfig
import com.example.stock.navigation.AllScreens
import com.example.stock.core.domain.dataimport.ImportFormat
import com.example.stock.core.data.LicenseManager
import com.example.stock.core.ui.theme.SettingHeader
import com.example.stock.core.domain.model.AppThemeColor
import com.example.stock.core.ui.theme.themedColor
import com.example.stock.feature.setting.theme.AppThemeViewModel
import com.example.stock.feature.setting.theme.ThemePickerDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsMainScreen(
    onNavigate: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
    themeViewModel: AppThemeViewModel = hiltViewModel()
) {
    // 主題顏色（2026-12-18 從避險設定搬過來，Basic 也有，整個 App 一起換）
    val theme by themeViewModel.theme.collectAsStateWithLifecycle()
    var showThemePicker by remember { mutableStateOf(false) }
    if (showThemePicker) {
        ThemePickerDialog(
            current = theme ?: AppThemeColor.DEFAULT,
            onDismiss = { showThemePicker = false },
            onPick = { picked ->
                themeViewModel.setTheme(picked)
                showThemePicker = false
            }
        )
    }
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // --- 本地備份：存 zip 到自選位置／從 zip 還原 ---
    val isLocalBackupLoading by viewModel.isLocalBackupLoading.collectAsState()
    val localBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        uri?.let {
            viewModel.backupToFile(it) { success ->
                Toast.makeText(context, if (success) "本地備份成功" else "本地備份失敗", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val localRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        // 先檢查、不覆蓋；通過後由下面的確認框決定要不要還原（雜項 22）
        uri?.let {
            viewModel.inspectRestoreFile(it) { message ->
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        }
    }
    val preRestoreSavedAt by viewModel.preRestoreSavedAt.collectAsState()
    val pendingLocalRestore by viewModel.pendingLocalRestore.collectAsState()
    pendingLocalRestore?.let { pending ->
        RestoreConfirmDialog(
            details = if (pending.isUndo) {
                RestoreConfirmDetails.undo(pending.info)
            } else {
                RestoreConfirmDetails.local(pending.info)
            },
            onConfirm = {
                viewModel.confirmLocalRestore { success, message ->
                    // 成功時 LocalBackupManager 會自己顯示訊息並重啟
                    if (!success) Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                }
            },
            onDismiss = { viewModel.cancelLocalRestore() }
        )
    }


    // --- 匯出 CSV 的 Launcher ---
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        uri?.let {
            scope.launch {
                val transactions = viewModel.getAllTransactionsForExport()
                val csvString = com.example.stock.core.util.CsvManager.exportToCsv(transactions)
                context.contentResolver.openOutputStream(it)?.use { outputStream ->
                    outputStream.write(csvString.toByteArray())
                }
                Toast.makeText(context, "匯出成功", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val settingCategories = remember {
        val coreCategories = listOf(SettingCategory.TaiwanStock)
        // 核心分類 ＋ flavor 提供的分類（basic 為空）
        coreCategories.map { it.toItem() } + viewModel.settingsEntries.map { it.toItem() }
    }

    var expandedCategoryTitle by rememberSaveable { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            // 設定是底部分頁的第一頁，不顯示返回箭頭（2026-12-17）
            TopAppBar(title = { Text("設定") })
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
        ) {
            item {
                SettingHeader(
                    text = "交易市場設定",
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            itemsIndexed(settingCategories) { index, category ->
                val isExpanded = expandedCategoryTitle == category.title
                // 箭頭旋轉動畫
                val rotation by animateFloatAsState(
                    targetValue = if (isExpanded) 180f else 0f,
                    label = "arrow"
                )

                Column {
                    // 1. 主分類 ListItem
                    ListItem(
                        headlineContent = {
                            Text(
                                category.title,
                                style = MaterialTheme.typography.titleMedium
                            )
                        },
                        leadingContent = {
                            Icon(
                                category.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        // 箭頭改為向下，並綁定旋轉動畫
                        trailingContent = {
                            Icon(
                                Icons.Default.KeyboardArrowDown,
                                contentDescription = "展開",
                                modifier = Modifier.rotate(rotation)
                            )
                        },
                        modifier = Modifier.clickable {
                            if (isExpanded) {
                                expandedCategoryTitle = null // 收合
                            } else {
                                expandedCategoryTitle = category.title // 展開
                                // 自動滑動到該項目 (index + 1 是因為前面有一個 Header item)
                                coroutineScope.launch {
                                    delay(100)
                                    listState.animateScrollToItem(index + 1)
                                }
                            }
                        }
                    )

                    // 2. 展開的子選項區域
                    AnimatedVisibility(visible = isExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(themedColor(Color(0xFFF8FAFC), MaterialTheme.colorScheme.surfaceContainer)) // 給子選單一點點淺灰色背景做區隔
                        ) {
                            category.subItems.forEachIndexed { subIndex, subItem ->
                                ListItem(
                                    headlineContent = {
                                        Text(
                                            subItem.title,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    },
                                    modifier = Modifier
                                        .padding(start = 56.dp) // 讓文字往右縮進，對齊上面的標題
                                        .clickable {
                                            // 🟢 這裡才是真正執行導航跳轉的地方！
                                            onNavigate(subItem.route)
                                        },
                                    // 稍微修改背景色融入底色
                                    colors = androidx.compose.material3.ListItemDefaults.colors(
                                        containerColor = Color.Transparent
                                    )
                                )
                                // 畫子項目的分隔線 (最後一個不畫)
                                if (subIndex < category.subItems.size - 1) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 72.dp),
                                        thickness = 0.5.dp,
                                        color = themedColor(Color(0xFFE2E8F0), MaterialTheme.colorScheme.outlineVariant)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                SettingHeader(
                    text = "顯示設定",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
                ListItem(
                    headlineContent = { Text("顯示設定") },
                    supportingContent = { Text("最後更新時間、報價標籤、交易紀錄排版") },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.ViewAgenda,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier.clickable { onNavigate(AllScreens.DisplaySettings.route) }
                )
                ListItem(
                    headlineContent = { Text("主題顏色") },
                    supportingContent = { Text(theme?.label ?: "墨綠／石墨灰／深藍／紫") },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier.clickable { showThemePicker = true }
                )
                // 底部導覽列順序（2026-12-18）：前四個放導覽列，其他放「更多」
                ListItem(
                    headlineContent = { Text("底部導覽列") },
                    supportingContent = { Text("哪些頁面放在導覽列、「更多」裡的順序") },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier.clickable { onNavigate(AllScreens.NavOrderSettings.route) }
                )
                // 配息提醒（2026-12-15）：開關與要看哪幾種
                ListItem(
                    headlineContent = { Text("配息提醒") },
                    supportingContent = { Text("快除息、記股息提醒的開關與類型") },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier.clickable { onNavigate(AllScreens.DividendReminderSettings.route) }
                )
            }

            item {
                SettingHeader(
                    text = "雲端備份與同步",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
                
                ListItem(
                    headlineContent = { Text("Google Drive 雲端同步") },
                    supportingContent = { Text("備份您的交易紀錄至 Google 雲端硬碟") },
                    leadingContent = { 
                        Icon(
                            imageVector = Icons.Default.CloudSync, 
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        ) 
                    },
                    modifier = Modifier.clickable { onNavigate(com.example.stock.navigation.AllScreens.CloudBackup.route) }
                )
            }

            item {
                SettingHeader(
                    text = "本地備份",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
                ListItem(
                    headlineContent = { Text("備份到檔案") },
                    supportingContent = {
                        Text(if (isLocalBackupLoading) "處理中，請稍候..." else "存成 zip，可選手機、雲端硬碟資料夾或隨身碟；不需登入")
                    },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.SaveAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier.clickable(enabled = !isLocalBackupLoading) {
                        val time = SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault()).format(Date())
                        localBackupLauncher.launch("stock-note-backup-$time.zip")
                    }
                )
                ListItem(
                    headlineContent = { Text("從檔案還原") },
                    supportingContent = { Text("會覆蓋目前手機上的所有資料，並自動重啟 App") },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.Restore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier.clickable(enabled = !isLocalBackupLoading) {
                        localRestoreLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                    }
                )
                // 雜項 22 第二階段：有還原前自動保存的資料才顯示
                preRestoreSavedAt?.let { savedAt ->
                    ListItem(
                        headlineContent = { Text("復原上次還原") },
                        supportingContent = {
                            Text("回到上次還原前自動保存的資料（${BackupTimeFormat.format(savedAt)}）")
                        },
                        leadingContent = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        modifier = Modifier.clickable(enabled = !isLocalBackupLoading) {
                            viewModel.inspectUndoRestore { message ->
                                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                            }
                        }
                    )
                }
            }

            // 卡 2a：從其他記帳 App 轉入（預覽匯入），2026-11-21 驗收通過後開放給 release
            item {
                SettingHeader(
                    text = "資料匯入",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
                ListItem(
                    headlineContent = { Text("從其他 App 轉入") },
                    supportingContent = { Text("用 AI 把舊 App 的紀錄轉成 CSV，預覽確認後再匯入") },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier.clickable { onNavigate(AllScreens.ImportPreview.route) }
                )
            }

            item {
                SettingHeader(
                    text = "帳戶管理",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
                ListItem(
                    headlineContent = { Text("管理多個帳戶") },
                    supportingContent = { Text("新增、修改或切換您的資產帳戶") },
                    leadingContent = { Icon(Icons.Default.Wallet, contentDescription = null) },
                    modifier = Modifier.clickable { onNavigate(com.example.stock.navigation.AllScreens.AccountManagement.route) }
                )
            }

            if (BuildConfig.DEBUG) {
                item {
                    SettingHeader(
                        text = "資料管理 (Debug)",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )

                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Button(
                            onClick = {
                                val prompt = ImportFormat.AI_PROMPT
                                scope.launch {
                                    val clipData = ClipData.newPlainText("AI_PROMPT", prompt)
                                    clipboard.setClipEntry(clipData.toClipEntry())
                                }
                                Toast.makeText(context, "已複製 AI 圖片轉 CSV 指令", Toast.LENGTH_LONG).show()
                            },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                        ) {
                            Text("📋 複製 AI 圖片轉 CSV 指令")
                        }

                        Button(
                            onClick = {
                                val fileName = "Stock_Backup_${System.currentTimeMillis()}.csv"
                                exportLauncher.launch(fileName)
                            },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Text("📤 匯出資料 (CSV)")
                        }
                    }
                }
            }

            item {
                if (BuildConfig.DEBUG) {
                    Button(
                        onClick = {
                            val newKey = LicenseManager.generateRandomKey()
                            scope.launch {
                                val clipData = ClipData.newPlainText("VIP_KEY", newKey)
                                clipboard.setClipEntry(clipData.toClipEntry())
                            }
                            Toast.makeText(context, "已複製序號：$newKey", Toast.LENGTH_SHORT).show()
                            println("新產生的序號: $newKey")
                        },
                        modifier = Modifier.fillMaxWidth().padding(16.dp)
                    ) {
                        Text("🛠️ (開發者專用) 產生一組新序號")
                    }
                }
            }

            // 版本資訊：讓使用者知道裝的是哪一版；debug 另外顯示 applicationId 以分辨變體
            item {
                val versionText = buildString {
                    append("版本 ${BuildConfig.VERSION_NAME}（${BuildConfig.VERSION_CODE}）")
                    if (BuildConfig.DEBUG) append("\n${BuildConfig.APPLICATION_ID}")
                }
                Text(
                    text = versionText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp)
                )
            }
        }
    }
}