package com.passvault.app.ui.screen.editor

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.passvault.app.data.repository.CategoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.passvault.app.domain.model.Category

data class CatManageUiState(
    val categories: List<Category> = emptyList(),
    val showAddDialog: Boolean = false,
    val showEditDialog: Boolean = false,
    val editingCategory: Category? = null,
    val newName: String = "",
    val error: String? = null
)

@HiltViewModel
class CategoryManageViewModel @Inject constructor(
    private val categoryRepository: CategoryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CatManageUiState())
    val uiState: StateFlow<CatManageUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            categoryRepository.ensureDefaults()
            categoryRepository.getAllCategories().collect { cats ->
                _uiState.value = _uiState.value.copy(categories = cats)
            }
        }
    }

    fun showAddDialog() { _uiState.value = _uiState.value.copy(showAddDialog = true, newName = "", error = null) }
    fun dismissAddDialog() { _uiState.value = _uiState.value.copy(showAddDialog = false, newName = "", error = null) }
    fun showEditDialog(cat: Category) { _uiState.value = _uiState.value.copy(showEditDialog = true, editingCategory = cat, newName = cat.name, error = null) }
    fun dismissEditDialog() { _uiState.value = _uiState.value.copy(showEditDialog = false, editingCategory = null, newName = "", error = null) }
    fun onNewNameChanged(name: String) { _uiState.value = _uiState.value.copy(newName = name, error = null) }

    fun addCategory() {
        viewModelScope.launch {
            val result = categoryRepository.saveCategory(_uiState.value.newName)
            if (result != null) {
                _uiState.value = _uiState.value.copy(showAddDialog = false, newName = "")
            } else {
                _uiState.value = _uiState.value.copy(error = "分类已存在或名称为空")
            }
        }
    }

    fun updateCategory() {
        val state = _uiState.value
        val cat = state.editingCategory ?: return
        viewModelScope.launch {
            val ok = categoryRepository.renameCategory(cat.id, state.newName)
            if (ok) {
                _uiState.value = state.copy(showEditDialog = false, editingCategory = null, newName = "")
            } else {
                _uiState.value = state.copy(error = "重命名失败：名称重复或为空")
            }
        }
    }

    fun deleteCategory(cat: Category) {
        viewModelScope.launch {
            categoryRepository.deleteCategory(cat.id)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryManageScreen(
    onBack: () -> Unit,
    viewModel: CategoryManageViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("管理分类") },
                navigationIcon = { IconButton(onClick = onBack) { Text("←") } },
                actions = {
                    IconButton(onClick = viewModel::showAddDialog) {
                        Icon(Icons.Default.Add, "添加分类")
                    }
                }
            )
        }
    ) { padding ->
        if (uiState.categories.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("暂无分类，点击右上角添加", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                items(uiState.categories, key = { it.id }) { cat ->
                    ListItem(
                        headlineContent = { Text(cat.name) },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { viewModel.showEditDialog(cat) }) {
                                    Icon(Icons.Default.Edit, "编辑")
                                }
                                IconButton(onClick = { viewModel.deleteCategory(cat) }) {
                                    Icon(Icons.Default.Delete, "删除", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    // Add dialog
    if (uiState.showAddDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissAddDialog,
            title = { Text("添加分类") },
            text = {
                Column {
                    OutlinedTextField(
                        value = uiState.newName,
                        onValueChange = viewModel::onNewNameChanged,
                        label = { Text("分类名称") },
                        singleLine = true,
                        isError = uiState.error != null
                    )
                    if (uiState.error != null) {
                        Text(uiState.error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = viewModel::addCategory) { Text("添加") } },
            dismissButton = { TextButton(onClick = viewModel::dismissAddDialog) { Text("取消") } }
        )
    }

    // Edit dialog
    if (uiState.showEditDialog && uiState.editingCategory != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissEditDialog,
            title = { Text("编辑分类") },
            text = {
                Column {
                    OutlinedTextField(
                        value = uiState.newName,
                        onValueChange = viewModel::onNewNameChanged,
                        label = { Text("分类名称") },
                        singleLine = true,
                        isError = uiState.error != null
                    )
                    if (uiState.error != null) {
                        Text(uiState.error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = viewModel::updateCategory) { Text("保存") } },
            dismissButton = { TextButton(onClick = viewModel::dismissEditDialog) { Text("取消") } }
        )
    }
}
