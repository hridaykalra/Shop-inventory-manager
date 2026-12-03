package com.dukandost.catalogue.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import androidx.paging.PagingSource

@Dao
interface CatalogueDao {
    @Query("SELECT * FROM categories WHERE parentId IS :parentId ORDER BY sortOrder, name COLLATE NOCASE")
    fun observeCategories(parentId: String?): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder, name COLLATE NOCASE")
    fun observeAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories")
    suspend fun allCategories(): List<CategoryEntity>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM categories WHERE parentId IS :parentId")
    suspend fun nextCategoryOrder(parentId: String?): Int

    @Query("SELECT * FROM products ORDER BY id")
    suspend fun allProducts(): List<ProductEntity>

    @Query("SELECT * FROM product_aliases ORDER BY productId, alias")
    suspend fun allAliases(): List<ProductAliasEntity>

    @Query("SELECT * FROM price_history ORDER BY id")
    suspend fun allPriceHistory(): List<PriceHistoryEntity>

    @Query("SELECT * FROM products")
    fun observeAllProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE categoryId = :categoryId ORDER BY name COLLATE NOCASE")
    fun observeProducts(categoryId: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE categoryId IN (:categoryIds) ORDER BY name COLLATE NOCASE")
    fun observeProductsInCategories(categoryIds: List<String>): Flow<List<ProductEntity>>

    @Query("""SELECT DISTINCT p.* FROM products p
        LEFT JOIN product_aliases a ON a.productId = p.id
        WHERE p.name LIKE '%' || :query || '%' COLLATE NOCASE
           OR p.brand LIKE '%' || :query || '%' COLLATE NOCASE
           OR p.sku LIKE '%' || :query || '%' COLLATE NOCASE
           OR p.barcode LIKE '%' || :query || '%' COLLATE NOCASE
           OR a.alias LIKE '%' || :query || '%' COLLATE NOCASE
        ORDER BY CASE WHEN p.name = :query COLLATE NOCASE THEN 0
                      WHEN p.barcode = :query THEN 1
                      WHEN p.sku = :query COLLATE NOCASE THEN 2 ELSE 3 END,
                 p.name COLLATE NOCASE""")
    fun searchProducts(query: String): Flow<List<ProductEntity>>

    @Query("""WITH RECURSIVE selected_tree(id) AS (
            SELECT id FROM categories
            WHERE (:selectedCategoryId IS NULL AND parentId IS NULL) OR id = :selectedCategoryId
            UNION ALL
            SELECT c.id FROM categories c JOIN selected_tree s ON c.parentId = s.id
            WHERE :selectedCategoryId IS NULL
        ),
        matched_categories(id) AS (
            SELECT id FROM categories WHERE :query != '' AND name LIKE '%' || :query || '%' COLLATE NOCASE
        ),
        category_tree(id) AS (
            SELECT id FROM matched_categories
            UNION ALL
            SELECT c.id FROM categories c JOIN category_tree t ON c.parentId = t.id
        )
        SELECT p.* FROM products p
        WHERE (:query = '' AND p.categoryId IN (SELECT id FROM selected_tree))
           OR (:query != '' AND (
                p.name LIKE '%' || :query || '%' COLLATE NOCASE
             OR p.brand LIKE '%' || :query || '%' COLLATE NOCASE
             OR p.sku LIKE '%' || :query || '%' COLLATE NOCASE
             OR p.barcode LIKE '%' || :query || '%' COLLATE NOCASE
             OR EXISTS (SELECT 1 FROM product_aliases a WHERE a.productId = p.id AND a.alias LIKE '%' || :query || '%' COLLATE NOCASE)
             OR p.categoryId IN (SELECT id FROM category_tree)
           ))
        ORDER BY CASE WHEN p.name = :query COLLATE NOCASE THEN 0
                      WHEN p.barcode = :query THEN 1
                      WHEN p.sku = :query COLLATE NOCASE THEN 2 ELSE 3 END,
                 p.name COLLATE NOCASE""")
    fun pageProducts(selectedCategoryId: String?, query: String): PagingSource<Int, ProductEntity>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun product(id: String): ProductEntity?

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun category(id: String): CategoryEntity?

    @Query("SELECT * FROM product_aliases WHERE productId=:productId")
    suspend fun aliases(productId: String): List<ProductAliasEntity>

    @Query("SELECT alias FROM product_aliases WHERE productId=:productId ORDER BY alias COLLATE NOCASE")
    suspend fun aliasNames(productId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Query("UPDATE categories SET parentId=:parentId, sortOrder=:sortOrder, updatedAt=:updatedAt WHERE id=:id")
    suspend fun moveCategory(id: String, parentId: String?, sortOrder: Int, updatedAt: Long): Int

    @Query("UPDATE categories SET sortOrder=:sortOrder, updatedAt=:updatedAt WHERE id=:id")
    suspend fun setCategoryOrder(id: String, sortOrder: Int, updatedAt: Long): Int

    @Query("UPDATE categories SET name=:name, hidden=:hidden, updatedAt=:updatedAt WHERE id=:id")
    suspend fun updateCategory(id: String, name: String, hidden: Boolean, updatedAt: Long): Int

    @Query("DELETE FROM categories WHERE id=:id")
    suspend fun deleteCategory(id: String): Int

    @Query("UPDATE products SET categoryId=:destinationId, updatedAt=:updatedAt WHERE categoryId=:sourceId")
    suspend fun moveProducts(sourceId: String, destinationId: String, updatedAt: Long): Int

    @Query("DELETE FROM products WHERE categoryId IN (:categoryIds)")
    suspend fun deleteProductsInCategories(categoryIds: List<String>): Int

    @Query("DELETE FROM products")
    suspend fun deleteAllProducts()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProducts(products: List<ProductEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAliases(aliases: List<ProductAliasEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPriceHistory(history: PriceHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPriceHistory(items: List<PriceHistoryEntity>)

    @Query("SELECT * FROM price_history WHERE productId=:productId ORDER BY changedAt DESC")
    suspend fun priceHistory(productId: String): List<PriceHistoryEntity>

    @Query("UPDATE products SET name=:name, priceMinor=:price, categoryId=:categoryId, description=:description, brand=:brand, barcode=:barcode, sku=:sku, unit=:unit, packSize=:packSize, notes=:notes, imagePath=:imagePath, favorite=:favorite, updatedAt=:updatedAt WHERE id=:id")
    suspend fun updateProduct(
        id: String, name: String, price: Long, categoryId: String, description: String?, brand: String?,
        barcode: String?, sku: String?, unit: String?, packSize: String?, notes: String?, imagePath: String?, favorite: Boolean, updatedAt: Long,
    ): Int

    @Query("DELETE FROM product_aliases WHERE productId=:productId")
    suspend fun deleteAliases(productId: String)

    @Query("DELETE FROM products WHERE id=:id")
    suspend fun deleteProduct(id: String): Int
}
