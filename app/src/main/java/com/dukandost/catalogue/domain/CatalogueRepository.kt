package com.dukandost.catalogue.domain

import com.dukandost.catalogue.data.database.CategoryEntity
import com.dukandost.catalogue.data.database.ProductEntity
import com.dukandost.catalogue.data.database.ProductAliasEntity
import com.dukandost.catalogue.data.database.PriceHistoryEntity
import kotlinx.coroutines.flow.Flow
import androidx.paging.PagingData

interface CatalogueRepository {
    fun observeCategories(parentId: String? = null): Flow<List<CategoryEntity>>
    fun observeAllCategories(): Flow<List<CategoryEntity>>
    fun observeProducts(categoryId: String): Flow<List<ProductEntity>>
    fun observeAllProducts(): Flow<List<ProductEntity>>
    fun searchProducts(query: String): Flow<List<ProductEntity>>
    fun pagedProducts(selectedCategoryId: String?, query: String): Flow<PagingData<ProductEntity>>
    suspend fun createCategory(name: String, parentId: String? = null): CategoryEntity
    suspend fun renameCategory(id: String, name: String)
    suspend fun setCategoryHidden(id: String, hidden: Boolean)
    suspend fun moveCategory(categoryId: String, newParentId: String?)
    suspend fun reorderCategory(categoryId: String, direction: Int)
    suspend fun deleteCategory(id: String, strategy: CategoryDeletionStrategy)
    suspend fun createProduct(product: ProductEntity, aliases: List<String> = emptyList())
    suspend fun getProduct(id: String): ProductEntity?
    suspend fun getAliases(id: String): List<String>
    suspend fun getPriceHistory(id: String): List<PriceHistoryEntity>
    suspend fun updateProduct(product: ProductEntity, aliases: List<String>? = null)
    suspend fun deleteProduct(id: String)
}

sealed interface CategoryDeletionStrategy {
    data class MoveContentsTo(val destinationCategoryId: String) : CategoryDeletionStrategy
    data object DeleteSubtree : CategoryDeletionStrategy
}
