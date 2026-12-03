package com.dukandost.catalogue

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dukandost.catalogue.backup.CatalogueBackupService
import com.dukandost.catalogue.core.images.ProductImageStore
import com.dukandost.catalogue.data.database.CatalogueDatabase
import com.dukandost.catalogue.data.database.ProductEntity
import com.dukandost.catalogue.data.repository.RoomCatalogueRepository
import com.dukandost.catalogue.domain.EditMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CatalogueBackupRestoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun restoreReplacesRecordsAndRepeatingItDoesNotDuplicate() = runBlocking {
        val source = Room.inMemoryDatabaseBuilder(context, CatalogueDatabase::class.java).allowMainThreadQueries().build()
        val sourceImages = ProductImageStore(context)
        val sourceRepo = RoomCatalogueRepository(source, EditMode().apply { setEnabled(true) })
        val sourceCategory = sourceRepo.createCategory("Incoming")
        val incoming = ProductEntity(name = "Tea", priceMinor = 1500, categoryId = sourceCategory.id)
        sourceRepo.createProduct(incoming)
        val bytes = ByteArrayOutputStream().also { CatalogueBackupService(context, source, sourceImages).export(it) }.toByteArray()

        val target = Room.inMemoryDatabaseBuilder(context, CatalogueDatabase::class.java).allowMainThreadQueries().build()
        val targetRepo = RoomCatalogueRepository(target, EditMode().apply { setEnabled(true) })
        val oldCategory = targetRepo.createCategory("Old stock")
        targetRepo.createProduct(ProductEntity(name = "Rice", priceMinor = 5200, categoryId = oldCategory.id))
        val service = CatalogueBackupService(context, target, ProductImageStore(context))

        repeat(2) {
            val prepared = service.prepareRestore(ByteArrayInputStream(bytes))
            service.restore(prepared)
            assertEquals(listOf(incoming.id), target.catalogueDao().allProducts().map { it.id })
            assertNotEquals("Old category should be removed by replacement", oldCategory.id, target.catalogueDao().allCategories().single().id)
        }
        source.close()
        target.close()
    }
}
