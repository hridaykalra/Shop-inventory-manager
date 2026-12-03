package com.dukandost.catalogue

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dukandost.catalogue.data.database.CatalogueDatabase
import com.dukandost.catalogue.data.database.ProductEntity
import com.dukandost.catalogue.data.repository.RoomCatalogueRepository
import com.dukandost.catalogue.domain.CategoryDeletionStrategy
import com.dukandost.catalogue.domain.EditMode
import androidx.paging.PagingSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CatalogueRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, CatalogueDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val editMode = EditMode()
    private val repository = RoomCatalogueRepository(database, editMode)

    @After fun closeDatabase() { database.close() }

    @Test fun mutationsAreReadOnlyUntilEditModeIsEnabled() = runBlocking {
        try {
            repository.createCategory("Staples")
            assertTrue("Expected read-only mode to reject writes", false)
        } catch (_: IllegalStateException) {
            assertTrue(database.catalogueDao().allCategories().isEmpty())
        }
    }

    @Test fun arbitraryNestingCanBeBrowsedAndCircularMovesAreRejected() = runBlocking {
        editMode.setEnabled(true)
        val root = repository.createCategory("Salt")
        var parent = root
        repeat(12) { parent = repository.createCategory("Level $it", parent.id) }
        val leaf = repository.createCategory("Brands", parent.id)
        try {
            repository.moveCategory(root.id, leaf.id)
            assertTrue("Expected circular move to fail", false)
        } catch (_: IllegalArgumentException) { }
        val product = ProductEntity(name = "Tata Salt", priceMinor = 1899, categoryId = leaf.id)
        repository.createProduct(product, listOf("iodised salt", "table salt"))
        assertEquals(listOf(product.id), repository.searchProducts("iodised").first().map { it.id })
    }

    @Test fun categoryDeletionRequiresAndAppliesAnExplicitStrategy() = runBlocking {
        editMode.setEnabled(true)
        val root = repository.createCategory("Pantry")
        val child = repository.createCategory("Tea", root.id)
        val destination = repository.createCategory("Drinks")
        repository.createProduct(ProductEntity(name = "Assam Tea", priceMinor = 2200, categoryId = child.id))
        repository.deleteCategory(root.id, CategoryDeletionStrategy.MoveContentsTo(destination.id))
        assertTrue(database.catalogueDao().category(root.id) == null)
        assertEquals(destination.id, database.catalogueDao().allProducts().single().categoryId)
        assertEquals(destination.id, database.catalogueDao().category(child.id)?.parentId)
    }

    @Test fun categoryProductPagesDoNotIncludeSiblingOrChildCategoryProducts() = runBlocking {
        editMode.setEnabled(true)
        val groceries = repository.createCategory("Groceries")
        val rice = repository.createCategory("Rice", groceries.id)
        val household = repository.createCategory("Household")
        val groceriesProduct = ProductEntity(name = "Lentils", priceMinor = 100, categoryId = groceries.id)
        val riceProduct = ProductEntity(name = "Basmati", priceMinor = 200, categoryId = rice.id)
        val householdProduct = ProductEntity(name = "Soap", priceMinor = 300, categoryId = household.id)
        repository.createProduct(groceriesProduct)
        repository.createProduct(riceProduct)
        repository.createProduct(householdProduct)

        suspend fun productsFor(categoryId: String?): List<ProductEntity> {
            val result = database.catalogueDao().pageProducts(categoryId, "").load(
                PagingSource.LoadParams.Refresh(key = null, loadSize = 20, placeholdersEnabled = false),
            )
            return (result as PagingSource.LoadResult.Page).data
        }

        assertEquals(listOf(groceriesProduct.id), productsFor(groceries.id).map { it.id })
        assertEquals(listOf(riceProduct.id), productsFor(rice.id).map { it.id })
        assertEquals(listOf(householdProduct.id), productsFor(household.id).map { it.id })
        assertEquals(setOf(groceriesProduct.id, riceProduct.id, householdProduct.id), productsFor(null).map { it.id }.toSet())
    }
}
