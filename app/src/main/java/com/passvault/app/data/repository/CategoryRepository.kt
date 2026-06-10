package com.passvault.app.data.repository

import com.passvault.app.data.local.db.dao.CategoryDao
import com.passvault.app.data.local.db.entity.CategoryEntity
import com.passvault.app.domain.model.Category
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRepository @Inject constructor(
    private val categoryDao: CategoryDao
) {
    companion object {
        val DEFAULT_CATEGORIES = listOf(
            "社交媒体" to 0,
            "银行" to 1,
            "工作" to 2,
            "邮箱" to 3,
            "购物" to 4,
            "其他" to 5
        )
    }

    fun getAllCategories(): Flow<List<Category>> {
        return categoryDao.getAll().map { entities ->
            entities.map { Category(it.id, it.name, it.sortOrder) }
        }
    }

    suspend fun initializeDefaultCategories() {
        val existing = categoryDao.getAllList()
        if (existing.isEmpty()) {
            DEFAULT_CATEGORIES.forEach { (name, order) ->
                categoryDao.insert(
                    CategoryEntity(
                        id = UUID.randomUUID().toString(),
                        name = name,
                        sortOrder = order
                    )
                )
            }
        }
    }

    suspend fun ensureDefaults() {
        initializeDefaultCategories()
    }

    suspend fun saveCategory(name: String, id: String? = null): Category? {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return null
        
        // Check for duplicate name (skip if updating the same entity)
        val existing = categoryDao.getAllList()
        if (existing.any { it.name.equals(trimmed, ignoreCase = true) && it.id != id }) {
            return null // duplicate
        }
        
        val entity = if (id != null) {
            CategoryEntity(id = id, name = trimmed)
        } else {
            val maxOrder = existing.maxOfOrNull { it.sortOrder } ?: 0
            CategoryEntity(name = trimmed, sortOrder = maxOrder + 1)
        }
        categoryDao.insert(entity)
        return Category(entity.id, entity.name, entity.sortOrder)
    }

    suspend fun renameCategory(id: String, newName: String): Boolean {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return false
        val existing = categoryDao.getAllList()
        if (existing.any { it.name.equals(trimmed, ignoreCase = true) && it.id != id }) return false
        categoryDao.getById(id)?.let {
            categoryDao.insert(it.copy(name = trimmed))
            return true
        }
        return false
    }

    suspend fun deleteCategory(id: String) {
        categoryDao.getById(id)?.let { categoryDao.delete(it) }
    }
}
