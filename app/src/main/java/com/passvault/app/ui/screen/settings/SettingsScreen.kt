package com.passvault.app.ui.screen.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.passvault.app.ui.component.SecureTextField
import com.passvault.app.ui.screen.lock.BiometricAuthManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onHealthClick: () -> Unit = {},
    onSyncClick: () -> Unit = {},
    onLockAndExit: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showExitDialog by remember { mutableStateOf(false) }
    var showBiometricSetup by remember { mutableStateOf(false) }
    var setupPassword by remember { mutableStateOf("") }
    var setupPasswordError by remember { mutableStateOf<String?>(null) }
    var showLockTimeoutDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val biometricManager = remember { BiometricAuthManager() }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("退出应用") },
            text = { Text("将锁定密码库并退出应用，重新打开需要输入主密码。") },
            confirmButton = {
                TextButton(onClick = {
                    showExitDialog = false
                    viewModel.lock()
                    onLockAndExit()
                }) { Text("确定退出") }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) { Text("取消") }
            }
        )
    }

    if (showBiometricSetup) {
        AlertDialog(
            onDismissRequest = {
                showBiometricSetup = false
                setupPassword = ""
                setupPasswordError = null
            },
            title = { Text("设置生物识别") },
            text = {
                Column {
                    Text("请输入主密码以启用生物识别解锁", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    SecureTextField(
                        value = setupPassword,
                        onValueChange = { setupPassword = it; setupPasswordError = null },
                        label = "主密码",
                        isPassword = true,
                        onDone = {
                            val ok = viewModel.verifyAndSaveBiometric(setupPassword.toCharArray(), context, biometricManager)
                            if (ok) {
                                showBiometricSetup = false
                                setupPassword = ""
                                viewModel.setBiometricEnabled(true)
                            } else {
                                setupPasswordError = "主密码错误"
                                setupPassword = ""
                            }
                        }
                    )
                    if (setupPasswordError != null) {
                        Text(setupPasswordError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val ok = viewModel.verifyAndSaveBiometric(setupPassword.toCharArray(), context, biometricManager)
                    if (ok) {
                        showBiometricSetup = false
                        setupPassword = ""
                        viewModel.setBiometricEnabled(true)
                    } else {
                        setupPasswordError = "主密码错误"
                        setupPassword = ""
                    }
                }) { Text("确认") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showBiometricSetup = false
                    setupPassword = ""
                    setupPasswordError = null
                }) { Text("取消") }
            }
        )
    }

    if (showLockTimeoutDialog) {
        AlertDialog(
            onDismissRequest = { showLockTimeoutDialog = false },
            title = { Text("自动锁定时间") },
            text = {
                Column {
                    listOf(0 to "立即", 1 to "1 分钟", 5 to "5 分钟").forEach { (value, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setLockTimeout(value)
                                    showLockTimeoutDialog = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = uiState.lockTimeout == value,
                                onClick = {
                                    viewModel.setLockTimeout(value)
                                    showLockTimeoutDialog = false
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLockTimeoutDialog = false }) { Text("取消") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Text("←")
                    }
                }
            )
        }
    ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "安全",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SettingRow(
                        icon = Icons.Default.Fingerprint,
                        title = "生物识别解锁",
                        subtitle = "使用指纹或面部快速解锁",
                        action = {
                            Switch(
                                checked = uiState.biometricEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled) {
                                        showBiometricSetup = true
                                        setupPasswordError = null
                                    } else {
                                        biometricManager.disableBiometric(context)
                                        viewModel.setBiometricEnabled(false)
                                    }
                                }
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "常规",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SettingRow(
                        icon = Icons.Default.Lock,
                        title = "自动锁定时间",
                        subtitle = when (uiState.lockTimeout) {
                            0 -> "立即"
                            1 -> "1 分钟"
                            5 -> "5 分钟"
                            else -> "立即"
                        },
                        action = {
                            Icon(Icons.Default.ChevronRight, contentDescription = null)
                        },
                        modifier = Modifier.clickable { showLockTimeoutDialog = true }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "数据",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SettingRow(
                        icon = Icons.Default.HealthAndSafety,
                        title = "密码健康检查",
                        subtitle = "检测弱密码、重复密码和泄露",
                        action = {
                            Icon(Icons.Default.ChevronRight, contentDescription = null)
                        },
                        modifier = Modifier.clickable { onHealthClick() }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SettingRow(
                        icon = Icons.Default.Sync,
                        title = "云同步",
                        subtitle = "端到端加密同步到 Google Drive 或 WebDAV",
                        action = {
                            Icon(Icons.Default.ChevronRight, contentDescription = null)
                        },
                        modifier = Modifier.clickable { onSyncClick() }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = { showExitDialog = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Icon(Icons.Default.ExitToApp, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("锁定并退出")
            }
        }
    }
}

@Composable
fun SettingRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    action: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.padding(8.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        action()
    }
}
