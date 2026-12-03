package com.dukandost.catalogue.data.repository

import androidx.room.withTransaction
import com.dukandost.catalogue.data.database.CategoryEntity
import com.dukandost.catalogue.data.database.CatalogueDatabase
import com.dukandost.catalogue.data.database.ProductEntity
import com.dukandost.catalogue.data.database.ProductAliasEntity
import com.dukandost.catalogue.data.database.PriceHistoryEntity
import com.dukandost.catalogue.domain.CatalogueRepository
import com.dukandost.catalogue.domain.CategoryDeletionStrategy
import com.dukandost.catalogue.domain.EditMode
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData

@Singleton
class RoomCatalogueRepository @Inject constructor(
    private val database: CatalogueDatabase,
    private val editMode: EditMode,
) : CatalogueRepository {
    private val dao get() = database.catalogueDao()

    override fun observeCategories(parentId: String?): Flow<List<CategoryEntity>> = dao.observeCategories(parentId)

    override fun observeAllCategories(): Flow<List<CategoryEntity>> = dao.observeAllCategories()

    override fun observeProducts(categoryId: String): Flow<List<ProductEntity>> = dao.observeProducts(categoryId)

    override fun observeAllProducts(): Flow<List<ProductEntity>> = dao.observeAllProducts()

    override fun searchProducts(query: String): Flow<List<ProductEntity>> = dao.searchProducts(query.trim())

    override fun pagedProducts(selectedCategoryId: String?, query: String): Flow<PagingData<ProductEntity>> =
        Pager(PagingConfig(pageSize = 40, prefetchDistance = 12, enablePlaceholders = false)) {
            dao.pageProducts(selectedCategoryId, query.trim())
        }.flow

    override suspend fun createCategory(name: String, parentId: String?): CategoryEntity {
        editMode.requireEnabled()
        require(name.isNotBlank()) { "Category name cannot be empty." }
        return database.withTransaction {
            require(parentId == null || dao.category(parentId) != null) { "Parent category does not exist." }
            CategoryEntity(name = name.trim(), parentId = parentId, sortOrder = dao.nextCategoryOrder(parentId)).also { dao.insertCategory(it) }
        }
    }

    override suspend fun moveCategory(categoryId: String, newParentId: String?) {
        editMode.requireEnabled()
        database.withTransaction {
            val all = dao.allCategories().associateBy { it.id }
            require(categoryId in all) { "Category does not exist." }
            require(newParentId == null || newParentId in all) { "Destination category does not exist." }
            var cursor = newParentId
            val visited = HashSet<String>()
            while (cursor != null) {
                require(cursor != categoryId) { "A category cannot be moved into itself or its descendants." }
                require(visited.add(cursor)) { "Existing category tree contains a cycle." }
                cursor = all[cursor]?.parentId
            }
            val nextOrder = dao.nextCategoryOrder(newParentId)
            check(dao.moveCategory(categoryId, newParentId, nextOrder, System.currentTimeMillis()) == 1)
        }
    }

    override suspend fun reorderCategory(categoryId: String, direction: Int) {
        editMode.requireEnabled()
        require(direction == -1 || direction == 1)
        database.withTransaction {
            val category = requireNotNull(dao.category(categoryId)) { "Category does not exist." }
            val siblings = dao.allCategories().filter { it.parentId == category.parentId }
                .sortedWith(compareBy<CategoryEntity> { it.sortOrder }.thenBy { it.name.lowercase() })
            val currentIndex = siblings.indexOfFirst { it.id == categoryId }
            val neighborIndex = currentIndex + direction
            if (currentIndex >= 0 && neighborIndex in siblings.indices) {
                val current = siblings[currentIndex]
                val neighbor = siblings[neighborIndex]
                dao.setCategoryOrder(current.id, neighbor.sortOrder, System.currentTimeMillis())
                dao.setCategoryOrder(neighbor.id, current.sortOrder, System.currentTimeMillis())
            }
        }
    }

    override suspend fun renameCategory(id: String, name: String) {
        editMode.requireEnabled()
        require(name.isNotBlank()) { "Category name cannot be empty." }
        check(dao.updateCategory(id, name.trim(), dao.category(id)?.hidden ?: false, System.currentTimeMillis()) == 1)
    }

    override suspend fun setCategoryHidden(id: String, hidden: Boolean) {
        editMode.requireEnabled()
        val category = requireNotNull(dao.category(id)) { "Category does not exist." }
        check(dao.updateCategory(id, category.name, hidden, System.currentTimeMillis()) == 1)
    }

    override suspend fun deleteCategory(id: String, strategy: CategoryDeletionStrategy) {
        editMode.requireEnabled()
        database.withTransaction {
            val categories = dao.allCategories().associateBy { it.id }
            require(id in categories) { "Category does not exist." }
            val descendants = descendantsOf(id, categories.values.toList())
            val subtreeIds = listOf(id) + descendants
            when (strategy) {
                is CategoryDeletionStrategy.MoveContentsTo -> {
                    val destination = strategy.destinationCategoryId
                    require(destination in categories && destination !in subtreeIds) { "Choose a category outside the subtree." }
                    subtreeIds.forEach { dao.moveProducts(it, destination, System.currentTimeMillis()) }
                    var nextOrder = dao.nextCategoryOrder(destination)
                    categories.values.filter { it.parentId == id }.sortedBy { it.sortOrder }.forEach {
                        dao.moveCategory(it.id, destination, nextOrder++, System.currentTimeMillis())
                    }
                }
                CategoryDeletionStrategy.DeleteSubtree -> {
                    dao.deleteProductsInCategories(subtreeIds)
                    descendants.asReversed().forEach { dao.deleteCategory(it) }
                }
            }
            check(dao.deleteCategory(id) == 1)
        }
    }

    override suspend fun createProduct(product: ProductEntity, aliases: List<String>) {
        editMode.requireEnabled()
        require(product.name.isNotBlank()) { "Product name cannot be empty." }
        require(product.priceMinor >= 0) { "Price cannot be negative." }
        require(dao.category(product.categoryId) != null) { "Choose an existing category." }
        database.withTransaction {
            val normalized = product.copy(name = product.name.trim(), updatedAt = System.currentTimeMillis())
            dao.insertProduct(normalized)
            dao.insertPriceHistory(PriceHistoryEntity(productId = normalized.id, priceMinor = normalized.priceMinor))
            aliases.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
                .map { ProductAliasEntity(normalized.id, it) }.takeIf { it.isNotEmpty() }?.let { dao.insertAliases(it) }
        }
    }

    override suspend fun getProduct(id: String): ProductEntity? = dao.product(id)

    override suspend fun getAliases(id: String): List<String> = dao.aliasNames(id)

    override suspend fun getPriceHistory(id: String): List<PriceHistoryEntity> = dao.priceHistory(id)

    override suspend fun updateProduct(product: ProductEntity, aliases: List<String>?) {
        editMode.requireEnabled()
        require(product.name.isNotBlank()) { "Product name cannot be empty." }
        require(product.priceMinor >= 0) { "Price cannot be negative." }
        database.withTransaction {
            val previous = requireNotNull(dao.product(product.id)) { "Product does not exist." }
            require(dao.category(product.categoryId) != null) { "Choose an existing category." }
            check(dao.updateProduct(
                product.id, product.name.trim(), product.priceMinor, product.categoryId, product.description,
                product.brand, product.barcode, product.sku, product.unit, product.packSize, product.notes,
                product.imagePath, product.favorite, System.currentTimeMillis(),
            ) == 1)
            if (previous.priceMinor != product.priceMinor) {
                dao.insertPriceHistory(PriceHistoryEntity(productId = product.id, priceMinor = product.priceMinor))
            }
            aliases?.let { values ->
                dao.deleteAliases(product.id)
                values.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
                    .map { ProductAliasEntity(product.id, it) }.takeIf { it.isNotEmpty() }?.let { dao.insertAliases(it) }
            }
        }
    }

    override suspend fun deleteProduct(id: String) {
        editMode.requireEnabled()
        require(dao.deleteProduct(id) == 1) { "Product does not exist." }
    }

    private fun descendantsOf(rootId: String, categories: List<CategoryEntity>): List<String> {
        val children = categories.groupBy { it.parentId }
        val result = mutableListOf<String>()
        val stack = ArrayDeque<String>().apply { add(rootId) }
        val visited = mutableSetOf(rootId)
        while (stack.isNotEmpty()) {
            val parent = stack.removeLast()
            children[parent].orEmpty().forEach { child ->
                require(visited.add(child.id)) { "Category tree contains a cycle." }
                result += child.id
                stack.add(child.id)
            }
        }
        return result
    }
}
