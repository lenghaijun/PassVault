package com.passvault.app.ui.screen.lock

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.passvault.app.ui.component.SecureTextField

@Composable
fun LockScreen(
    onUnlockSuccess: () -> Unit,
    onFirstLaunch: () -> Unit,
    viewModel: LockViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val activity = remember { context as? Activity }
    val biometricManager = remember { BiometricAuthManager() }

    LaunchedEffect(Unit) {
        viewModel.checkBiometric(context)
    }

    LaunchedEffect(uiState.isFirstLaunch) {
        if (uiState.isFirstLaunch) {
            onFirstLaunch()
        }
    }

    LaunchedEffect(uiState.isUnlocked) {
        if (uiState.isUnlocked) {
            onUnlockSuccess()
        }
    }

    if (uiState.isFirstLaunch) return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = null,
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "PassVault",
            style = MaterialTheme.typography.headlineLarge
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "请输入主密码解锁",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(24.dp))

        if (uiState.biometricEnabled) {
            IconButton(
                onClick = {
                    val act = activity as? androidx.fragment.app.FragmentActivity ?: return@IconButton
                    biometricManager.authenticate(
                        activity = act,
                        onSuccess = {
                            val password = biometricManager.decryptMasterPassword(context)
                            if (password != null) {
                                viewModel.unlockWithBiometric(password)
                            } else {
                                // Decryption failed — clear corrupt data
                                biometricManager.disableBiometric(context)
                                viewModel.setBiometricDataCleared()
                            }
                        },
                        onError = { error ->
                            if (error.contains("未录入") || error.contains("enrolled") || error.contains("No biometrics")) {
                                biometricManager.openBiometricSettings(context)
                            }
                        },
                        onFailed = { }
                    )
                },
                modifier = Modifier.size(80.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = "指纹解锁",
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = "点击使用指纹/面部解锁",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))
        }

        SecureTextField(
            value = uiState.password,
            onValueChange = viewModel::onPasswordChanged,
            label = "主密码",
            isPassword = true,
            enabled = uiState.lockoutSeconds == 0,
            onDone = viewModel::unlockWithPassword
        )

        if (uiState.lockoutSeconds > 0) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "已锁定，请等待 ${uiState.lockoutSeconds} 秒",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        if (uiState.error != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = uiState.error!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = viewModel::unlockWithPassword,
            enabled = uiState.password.isNotEmpty() && !uiState.isUnlocking && uiState.lockoutSeconds == 0,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (uiState.isUnlocking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text("解锁")
            }
        }
    }
}
