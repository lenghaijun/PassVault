package com.passvault.app.ui.screen.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.passvault.app.domain.service.PasswordStrength
import com.passvault.app.ui.component.SecureTextField
import com.passvault.app.ui.screen.lock.BiometricAuthManager

@Composable
fun SetupScreen(
    onSetupComplete: () -> Unit,
    viewModel: SetupViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val biometricManager = remember { BiometricAuthManager() }

    if (uiState.isComplete) {
        biometricManager.saveMasterPasswordForBiometric(
            context, uiState.masterPassword.toCharArray()
        )
        onSetupComplete()
        return
    }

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
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "设置主密码",
            style = MaterialTheme.typography.headlineLarge
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "主密码是访问您所有密码的唯一凭证\n请务必牢记，丢失后无法恢复",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(24.dp))

        SecureTextField(
            value = uiState.masterPassword,
            onValueChange = viewModel::onMasterPasswordChanged,
            label = "主密码 (≥8位，含大小写+数字)",
            isPassword = true
        )

        Spacer(modifier = Modifier.height(8.dp))

        PasswordStrengthBar(uiState.passwordStrength)

        Spacer(modifier = Modifier.height(16.dp))

        SecureTextField(
            value = uiState.confirmPassword,
            onValueChange = viewModel::onConfirmPasswordChanged,
            label = "确认主密码",
            isPassword = true
        )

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
            onClick = viewModel::setupMasterPassword,
            enabled = !uiState.isSettingUp,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (uiState.isSettingUp) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text("设置主密码")
            }
        }
    }
}

@Composable
fun PasswordStrengthBar(strength: PasswordStrength) {
    val (progress, color, label) = when (strength) {
        PasswordStrength.WEAK -> Triple(0.25f, MaterialTheme.colorScheme.error, "弱")
        PasswordStrength.FAIR -> Triple(0.50f, MaterialTheme.colorScheme.error, "一般")
        PasswordStrength.STRONG -> Triple(0.75f, MaterialTheme.colorScheme.primary, "强")
        PasswordStrength.VERY_STRONG -> Triple(1.0f, MaterialTheme.colorScheme.primary, "非常强")
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        LinearProgressIndicator(
            progress = progress,
            modifier = Modifier.fillMaxWidth(),
            color = color
        )
        Text(
            text = "密码强度: $label",
            style = MaterialTheme.typography.bodySmall,
            color = color
        )
    }
}
