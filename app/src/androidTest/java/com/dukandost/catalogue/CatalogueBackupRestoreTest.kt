package com.dukandost.catalogue

import android.content.Context
import android.graphics.Bitmap
import java.io.File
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
import org.junit.Assert.assertTrue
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

    @Test fun managedProductPhotoSurvivesBackupRestoreAndStoreRecreation() = runBlocking {
        val imagePath = "test-${java.util.UUID.randomUUID()}.jpg"
        val sourceFile = File(context.filesDir, "product-images/$imagePath").apply { parentFile?.mkdirs() }
        val bitmap = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
        sourceFile.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 100, it) }
        bitmap.recycle()

        val images = ProductImageStore(context)
        val source = Room.inMemoryDatabaseBuilder(context, CatalogueDatabase::class.java).allowMainThreadQueries().build()
        val sourceRepo = RoomCatalogueRepository(source, EditMode().apply { setEnabled(true) })
        try {
            val category = sourceRepo.createCategory("Photos")
            val product = ProductEntity(name = "Photo item", priceMinor = 1234, categoryId = category.id, imagePath = imagePath)
            sourceRepo.createProduct(product)
            val archive = ByteArrayOutputStream().also { CatalogueBackupService(context, source, images).export(it) }.toByteArray()

            val target = Room.inMemoryDatabaseBuilder(context, CatalogueDatabase::class.java).allowMainThreadQueries().build()
            try {
                val service = CatalogueBackupService(context, target, ProductImageStore(context))
                service.restore(service.prepareRestore(ByteArrayInputStream(archive)))
                val restored = target.catalogueDao().allProducts().single()
                assertEquals(imagePath, restored.imagePath)
                assertTrue("Managed image must remain available after store recreation", requireNotNull(ProductImageStore(context).file(restored.imagePath)).isFile)
            } finally {
                target.close()
            }
        } finally {
            source.close()
            images.delete(imagePath)
            sourceFile.delete()
        }
    }
}
