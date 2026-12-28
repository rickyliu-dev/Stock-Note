package com.example.stock.feature.setting.positionfile

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.stock.core.data.positionfile.DrivePositionFileStore
import com.example.stock.core.ui.component.SelectChip
import com.example.stock.core.util.DriveAuthResult
import com.example.stock.feature.setting.BackupTimeFormat

/** 雲端備份頁的「部位檔」：選一個帳戶，備份時把它的持股寫成雲端硬碟上看得到的小檔案 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PositionFileCard(
    isSignedIn: Boolean,
    viewModel: PositionFileViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val isWorking by viewModel.isWorking.collectAsState()
    if (!state.isAvailable) return

    val context = LocalContext.current
    val showMessage: (String) -> Unit = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }

    // 等待授權畫面回來後要選的帳戶
    var pendingAccountId by rememberSaveable { mutableStateOf<Long?>(null) }

    val authorizationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val accountId = pendingAccountId
        pendingAccountId = null
        if (result.resultCode != Activity.RESULT_OK || accountId == null) {
            showMessage("已取消 Google 授權，部位檔的設定沒有改變")
            return@rememberLauncherForActivityResult
        }
        when (val auth = viewModel.handleAuthorizationResult(result.data)) {
            is DriveAuthResult.Granted -> viewModel.selectAccount(accountId, auth.accessToken, showMessage)
            is DriveAuthResult.NeedsResolution,
            is DriveAuthResult.Failed -> showMessage("Google 授權失敗，部位檔的設定沒有改變")
        }
    }

    // 先要權限：同意過直接寫，沒同意過開授權畫面，回來後再寫
    val onSelectAccount: (Long) -> Unit = { accountId ->
        viewModel.requestAccess { auth ->
            when (auth) {
                is DriveAuthResult.Granted -> viewModel.selectAccount(accountId, auth.accessToken, showMessage)
                is DriveAuthResult.NeedsResolution -> {
                    pendingAccountId = accountId
                    authorizationLauncher.launch(
                        IntentSenderRequest.Builder(auth.pendingIntent.intentSender).build()
                    )
                }
                is DriveAuthResult.Failed -> showMessage("Google 授權失敗: ${auth.message}")
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text("部位檔", fontSize = 14.sp, color = Color.Gray)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip(
                    selected = state.selectedAccountId == null,
                    onClick = { viewModel.turnOff(showMessage) },
                    label = { Text("不上傳") },
                    enabled = !isWorking
                )
                state.accounts.forEach { account ->
                    SelectChip(
                        selected = state.selectedAccountId == account.id,
                        onClick = { onSelectAccount(account.id) },
                        label = { Text(account.name) },
                        enabled = isSignedIn && !isWorking
                    )
                }
            }
            Text(
                text = when {
                    !isSignedIn -> "請先登入 Google 帳號才能上傳部位檔"
                    state.hasLeftoverFile ->
                        "雲端的舊部位檔還沒刪掉，下次備份會再試，也可以自己到雲端硬碟的" +
                            "「${DrivePositionFileStore.FOLDER_NAME}」資料夾刪除"
                    state.selectedAccountId == null ->
                        "選一個帳戶，備份時會把它的持股寫到雲端硬碟的「${DrivePositionFileStore.FOLDER_NAME}」資料夾，" +
                            "只有代號、名稱、股數、平均成本和買進日，其他帳戶不會放進去"
                    state.updatedAt == null -> "還沒寫上雲端，按上面的帳戶可以再試一次"
                    else -> "上次更新：${BackupTimeFormat.format(state.updatedAt)}，之後每次備份會跟著更新"
                },
                modifier = Modifier.padding(top = 4.dp),
                fontSize = 12.sp,
                color = Color.Gray
            )
        }
    }
}
