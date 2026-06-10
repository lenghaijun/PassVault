package com.passvault.app.ui.screen.generator

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeneratorScreen(
    onDismiss: () -> Unit,
    onPasswordSelected: (String) -> Unit,
    viewModel: GeneratorViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("密码生成器")
            }
        },
        text = {
            Column {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = uiState.password,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = viewModel::generate) {
                            Icon(Icons.Default.AutoAwesome, "Regenerate")
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Text("长度: ${uiState.length}", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = uiState.length.toFloat(),
                    onValueChange = { viewModel.onLengthChanged(it.toInt()) },
                    valueRange = 8f..64f,
                    steps = 55
                )

                Spacer(Modifier.height(8.dp))

                Row { Text("字符类型", style = MaterialTheme.typography.labelLarge) }
                Row {
                    FilterChip(selected = uiState.includeUppercase, onClick = { viewModel.onUppercaseChanged(!uiState.includeUppercase) }, label = { Text("A-Z") })
                    Spacer(Modifier.width(8.dp))
                    FilterChip(selected = uiState.includeLowercase, onClick = { viewModel.onLowercaseChanged(!uiState.includeLowercase) }, label = { Text("a-z") })
                }
                Spacer(Modifier.height(4.dp))
                Row {
                    FilterChip(selected = uiState.includeDigits, onClick = { viewModel.onDigitsChanged(!uiState.includeDigits) }, label = { Text("0-9") })
                    Spacer(Modifier.width(8.dp))
                    FilterChip(selected = uiState.includeSymbols, onClick = { viewModel.onSymbolsChanged(!uiState.includeSymbols) }, label = { Text("!@#$") })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onPasswordSelected(uiState.password) }) {
                Text("使用此密码")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
