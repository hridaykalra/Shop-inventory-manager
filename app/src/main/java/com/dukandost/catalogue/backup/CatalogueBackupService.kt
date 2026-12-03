package com.dukandost.catalogue.backup

import android.content.Context
import android.graphics.BitmapFactory
import com.dukandost.catalogue.BuildConfig
import com.dukandost.catalogue.core.images.ProductImageStore
import com.dukandost.catalogue.data.database.CategoryEntity
import com.dukandost.catalogue.data.database.CatalogueDatabase
import com.dukandost.catalogue.data.database.PriceHistoryEntity
import com.dukandost.catalogue.data.database.ProductAliasEntity
import com.dukandost.catalogue.data.database.ProductEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject

data class BackupSummary(
    val products: Int,
    val categories: Int,
    val images: Int,
    val createdAt: String,
)

data class PreparedCatalogueRestore internal constructor(
    internal val directory: File,
    internal val snapshot: Snapshot,
    val summary: BackupSummary,
)

internal data class Snapshot(
    val categories: List<CategoryEntity>,
    val products: List<ProductEntity>,
    val aliases: List<ProductAliasEntity>,
    val history: List<PriceHistoryEntity>,
)

private data class ArchivePayload(val snapshot: Snapshot, val imageFiles: Map<String, File>)

private data class ArchiveContents(
    val manifest: JSONObject,
    val catalogue: ByteArray,
    val imagesDirectory: File,
    val imageNames: Set<String>,
)

@Singleton
class CatalogueBackupService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: CatalogueDatabase,
    private val images: ProductImageStore,
) {
    private val dao get() = database.catalogueDao()
    private val marker get() = File(context.noBackupFilesDir, "catalogue-restore.pending")

    suspend fun export(output: OutputStream) = withContext(Dispatchers.IO) {
        writeArchive(output)
    }

    suspend fun prepareRestore(input: InputStream): PreparedCatalogueRestore = withContext(Dispatchers.IO) {
        val stage = File(context.cacheDir, "catalogue-restore-${UUID.randomUUID()}")
        check(stage.mkdirs()) { "Couldn't prepare a safe restore workspace." }
        try {
            val archive = readArchive(input, stage)
            val manifest = archive.manifest
            require(manifest.optInt("formatVersion", -1) == FORMAT_VERSION) { "This backup version isn't supported." }
            val checksums = manifest.getJSONObject("files")
            val catalogueBytes = archive.catalogue
            require(sha256(catalogueBytes) == checksums.getString("catalogue.json")) { "Catalogue checksum doesn't match." }
            val expectedFiles = setOf("catalogue.json") + archive.imageNames.map { "images/$it" }
            val listedFiles = checksums.keys().asSequence().toSet()
            require(listedFiles == expectedFiles) { "Backup manifest file list doesn't match the archive." }
            val imageMetadata = manifest.getJSONObject("imageMetadata")
            require(imageMetadata.keys().asSequence().toSet() == archive.imageNames.map { "images/$it" }.toSet()) {
                "Backup image metadata doesn't match the archive."
            }
            for (fileName in archive.imageNames) {
                val file = File(archive.imagesDirectory, fileName)
                require(sha256(file) == checksums.getString("images/$fileName")) { "Image integrity check failed." }
                require(file.length() <= MAX_IMAGE_BYTES) { "A backup image is too large." }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                require(bounds.outWidth in 1..MAX_IMAGE_DIMENSION && bounds.outHeight in 1..MAX_IMAGE_DIMENSION) {
                    "Backup contains an invalid or oversized image."
                }
                val metadata = imageMetadata.getJSONObject("images/$fileName")
                require(metadata.optLong("sizeBytes", -1L) == file.length() &&
                    metadata.optInt("width", -1) == bounds.outWidth && metadata.optInt("height", -1) == bounds.outHeight &&
                    metadata.optString("mimeType") == bounds.outMimeType) { "Backup image metadata is inconsistent." }
                val sample = imageSampleSize(bounds.outWidth, bounds.outHeight, 512)
                val decoded = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                requireNotNull(decoded) { "Backup contains an unreadable photo." }.recycle()
            }
            val snapshot = parseSnapshot(String(catalogueBytes, Charsets.UTF_8))
            validate(snapshot, archive.imageNames)
            val counts = manifest.getJSONObject("recordCounts")
            require(
                counts.optInt("products", -1) == snapshot.products.size &&
                    counts.optInt("categories", -1) == snapshot.categories.size &&
                    counts.optInt("aliases", -1) == snapshot.aliases.size &&
                    counts.optInt("priceHistory", -1) == snapshot.history.size,
            ) {
                "Backup record counts don't match its catalogue."
            }
            val summary = BackupSummary(
                products = snapshot.products.size,
                categories = snapshot.categories.size,
                images = archive.imageNames.size,
                createdAt = manifest.optString("createdAt", "Unknown date"),
            )
            PreparedCatalogueRestore(stage, snapshot, summary)
        } catch (failure: Exception) {
            stage.deleteRecursively()
            throw failure
        }
    }

    suspend fun restore(prepared: PreparedCatalogueRestore) = withContext(Dispatchers.IO) {
        val safety = File(context.noBackupFilesDir, "catalogue-safety-${UUID.randomUUID()}.zip")
        try {
            writeArchive(safety.outputStream())
            replaceFrom(prepared, safety, recovery = false)
        } finally {
            if (!marker.exists()) safety.delete()
            prepared.directory.deleteRecursively()
        }
    }

    fun discard(prepared: PreparedCatalogueRestore) {
        prepared.directory.deleteRecursively()
    }

    /** Call before presenting catalogue UI. An interrupted replacement rolls back to its safety archive. */
    suspend fun recoverInterruptedRestore() = withContext(Dispatchers.IO) {
        if (!marker.exists()) return@withContext
        val record = JSONObject(marker.readText())
        val safety = requireNotNull(journalSafetyFile()) { "Catalogue restore journal is invalid." }
        if (record.optString("state") == "committed") {
            File(context.filesDir, "product-images.rollback").deleteRecursively()
            marker.delete()
            safety.delete()
            return@withContext
        }
        require(record.optString("state") == "pending") { "Catalogue restore journal has an unknown state." }
        require(safety.isFile) { "Catalogue restore was interrupted and its safety copy is missing." }
        val prepared = safety.inputStream().use { prepareRestore(it) }
        replaceFrom(prepared, safety, recovery = true)
    }

    private suspend fun replaceFrom(prepared: PreparedCatalogueRestore, safety: File, recovery: Boolean) {
        images.exclusive { replaceFromLocked(prepared, safety, recovery) }
    }

    private suspend fun replaceFromLocked(prepared: PreparedCatalogueRestore, safety: File, recovery: Boolean) {
        val imagesRoot = File(context.filesDir, "product-images")
        val previousImages = File(context.filesDir, "product-images.rollback")
        val stagedImages = File(prepared.directory, "images")
        val journalFile = if (recovery) marker else File(context.noBackupFilesDir, "catalogue-restore.pending")
        if (!recovery) {
            check(!journalFile.exists()) { "Another catalogue restore needs recovery first." }
            writeJournal("pending", safety)
        }
        var oldImagesMoved = false
        var newImagesInstalled = false
        var databaseCommitted = false
        try {
            previousImages.deleteRecursively()
            if (imagesRoot.exists()) {
                check(imagesRoot.renameTo(previousImages)) { "Couldn't stage the current product photos." }
                oldImagesMoved = true
            }
            if (stagedImages.exists()) check(stagedImages.renameTo(imagesRoot)) { "Couldn't install restored product photos." }
            else check(imagesRoot.mkdirs())
            newImagesInstalled = true
            database.withTransaction {
                val currentCategories = dao.allCategories()
                dao.deleteAllProducts()
                val descendantsFirst = postOrder(currentCategories)
                descendantsFirst.forEach { dao.deleteCategory(it) }
                val parentFirst = parentOrder(prepared.snapshot.categories)
                parentFirst.forEach { dao.insertCategory(it) }
                if (prepared.snapshot.products.isNotEmpty()) dao.insertProducts(prepared.snapshot.products)
                if (prepared.snapshot.aliases.isNotEmpty()) dao.insertAliases(prepared.snapshot.aliases)
                if (prepared.snapshot.history.isNotEmpty()) dao.insertPriceHistory(prepared.snapshot.history)
            }
            databaseCommitted = true
            if (!recovery) writeJournal("committed", safety)
            journalFile.delete()
            previousImages.deleteRecursively()
            if (recovery) safety.delete()
        } catch (failure: Exception) {
            if (databaseCommitted && !recovery) {
                val rollback = safety.inputStream().use { prepareRestore(it) }
                replaceFromLocked(rollback, safety, recovery = true)
                throw failure
            }
            if (newImagesInstalled) imagesRoot.deleteRecursively()
            val recoveredFiles = !oldImagesMoved || !previousImages.exists() || previousImages.renameTo(imagesRoot)
            if (!recovery && recoveredFiles) journalFile.delete()
            throw failure
        } finally {
            prepared.directory.deleteRecursively()
        }
    }

    private suspend fun writeArchive(output: OutputStream) {
        val stage = File(context.cacheDir, "catalogue-export-${UUID.randomUUID()}")
        check(stage.mkdirs()) { "Couldn't prepare catalogue backup files." }
        try {
            val payload = images.exclusive {
                database.withTransaction {
                    val categories = dao.allCategories()
                    val products = dao.allProducts()
                    val snapshot = Snapshot(categories, products, dao.allAliases(), dao.allPriceHistory())
                    val imagePaths = (categories.mapNotNull { it.imagePath } + products.mapNotNull { it.imagePath }).toSet()
                    var total = 0L
                    val staged = imagePaths.associateWith { relative ->
                        require(isSafeFileName(relative)) { "Catalogue contains an unsafe image path." }
                        val source = requireNotNull(images.file(relative))
                        require(source.isFile && source.length() <= MAX_IMAGE_BYTES) { "A catalogue photo is missing or too large for backup." }
                        total += source.length()
                        require(total <= MAX_BACKUP_BYTES) { "Catalogue images exceed the backup size limit." }
                        source.copyTo(File(stage, relative), overwrite = false)
                    }
                    ArchivePayload(snapshot, staged)
                }
            }
            val catalogue = snapshotJson(payload.snapshot).toString().toByteArray(Charsets.UTF_8)
            require(catalogue.size <= MAX_CATALOGUE_BYTES) { "Catalogue data is too large for this backup format." }
            require(catalogue.size.toLong() + payload.imageFiles.values.sumOf { it.length() } <= MAX_BACKUP_BYTES) {
                "Catalogue is larger than the supported backup size."
            }
            val hashes = JSONObject().put("catalogue.json", sha256(catalogue))
            val imageMetadata = JSONObject()
            payload.imageFiles.forEach { (name, file) ->
                val entry = "images/$name"
                hashes.put(entry, sha256(file))
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                require(bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outMimeType == "image/jpeg") { "A catalogue photo is unreadable." }
                imageMetadata.put(entry, JSONObject().put("sizeBytes", file.length()).put("width", bounds.outWidth).put("height", bounds.outHeight).put("mimeType", bounds.outMimeType))
            }
            val manifest = JSONObject()
                .put("formatVersion", FORMAT_VERSION)
                .put("applicationVersion", BuildConfig.VERSION_NAME)
                .put("createdAt", Instant.now().toString())
                .put("recordCounts", JSONObject().put("products", payload.snapshot.products.size).put("categories", payload.snapshot.categories.size).put("aliases", payload.snapshot.aliases.size).put("priceHistory", payload.snapshot.history.size))
                .put("imageMetadata", imageMetadata)
                .put("files", hashes)
            ZipOutputStream(output.buffered()).use { zip ->
                put(zip, "catalogue.json", catalogue)
                payload.imageFiles.forEach { (name, file) -> put(zip, "images/$name", file) }
                put(zip, "manifest.json", manifest.toString().toByteArray(Charsets.UTF_8))
            }
        } finally {
            stage.deleteRecursively()
        }
    }

    private fun readArchive(input: InputStream, stage: File): ArchiveContents {
        var manifestBytes: ByteArray? = null
        var catalogueBytes: ByteArray? = null
        val imagesFolder = File(stage, "images")
        check(imagesFolder.mkdirs())
        val imageNames = mutableSetOf<String>()
        var total = 0L
        var entryCount = 0
        ZipInputStream(BufferedInputStream(input)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(++entryCount <= MAX_ARCHIVE_ENTRIES) { "Backup has too many files." }
                require(!entry.isDirectory) { "Backup contains an unexpected directory." }
                val name = entry.name
                require(name == "manifest.json" || name == "catalogue.json" || (name.startsWith("images/") && isSafeFileName(name.removePrefix("images/")))) {
                    "Backup contains an unexpected file path."
                }
                val fileName = if (name.startsWith("images/")) name.removePrefix("images/") else null
                if (fileName != null) require(imageNames.add(fileName)) { "Backup contains duplicate entries." }
                if (name == "manifest.json") require(manifestBytes == null) { "Backup contains duplicate entries." }
                if (name == "catalogue.json") require(catalogueBytes == null) { "Backup contains duplicate entries." }
                val limit = when {
                    name.startsWith("images/") -> MAX_IMAGE_BYTES
                    name == "manifest.json" -> MAX_MANIFEST_BYTES
                    else -> MAX_CATALOGUE_BYTES
                }
                val destination = fileName?.let { File(imagesFolder, it) }
                val sink = if (destination == null) ByteArrayOutputStream() else null
                val buffer = ByteArray(16 * 1024)
                var read: Int
                var entryBytes = 0L
                val fileOutput = destination?.let { FileOutputStream(it) }
                try {
                    while (zip.read(buffer).also { read = it } >= 0) {
                        entryBytes += read
                        total += read
                        require(entryBytes <= limit && total <= MAX_BACKUP_BYTES) { "Backup is larger than the supported limit." }
                        if (fileOutput != null) fileOutput.write(buffer, 0, read) else requireNotNull(sink).write(buffer, 0, read)
                    }
                    fileOutput?.flush()
                } finally { fileOutput?.close() }
                if (name == "manifest.json") manifestBytes = requireNotNull(sink).toByteArray()
                if (name == "catalogue.json") catalogueBytes = requireNotNull(sink).toByteArray()
                zip.closeEntry()
            }
        }
        require(manifestBytes != null && catalogueBytes != null) { "This file isn't a Dukaan Saathi catalogue backup." }
        val manifest = JSONObject(String(requireNotNull(manifestBytes), Charsets.UTF_8))
        return ArchiveContents(manifest, requireNotNull(catalogueBytes), imagesFolder, imageNames)
    }

    private fun snapshotJson(snapshot: Snapshot): JSONObject = JSONObject()
        .put("categories", JSONArray().apply { snapshot.categories.forEach { put(categoryJson(it)) } })
        .put("products", JSONArray().apply { snapshot.products.forEach { put(productJson(it)) } })
        .put("aliases", JSONArray().apply { snapshot.aliases.forEach { put(JSONObject().put("productId", it.productId).put("alias", it.alias)) } })
        .put("priceHistory", JSONArray().apply { snapshot.history.forEach { put(JSONObject().put("id", it.id).put("productId", it.productId).put("priceMinor", it.priceMinor).put("changedAt", it.changedAt)) } })

    private fun categoryJson(item: CategoryEntity) = JSONObject()
        .put("id", item.id).put("name", item.name).put("parentId", item.parentId.json())
        .put("sortOrder", item.sortOrder).put("hidden", item.hidden).put("imagePath", item.imagePath.json())
        .put("createdAt", item.createdAt).put("updatedAt", item.updatedAt)

    private fun productJson(item: ProductEntity) = JSONObject()
        .put("id", item.id).put("name", item.name).put("priceMinor", item.priceMinor).put("categoryId", item.categoryId)
        .put("description", item.description.json()).put("brand", item.brand.json()).put("barcode", item.barcode.json())
        .put("sku", item.sku.json()).put("unit", item.unit.json()).put("packSize", item.packSize.json())
        .put("notes", item.notes.json()).put("imagePath", item.imagePath.json()).put("createdAt", item.createdAt)
        .put("updatedAt", item.updatedAt).put("favorite", item.favorite)

    private fun parseSnapshot(json: String): Snapshot {
        val root = JSONObject(json)
        val categories = root.getJSONArray("categories").objects().map { item -> CategoryEntity(
            id = item.getString("id"), name = item.getString("name"), parentId = item.nullableString("parentId"),
            sortOrder = item.optInt("sortOrder"), hidden = item.optBoolean("hidden"), imagePath = item.nullableString("imagePath"),
            createdAt = item.optLong("createdAt"), updatedAt = item.optLong("updatedAt"),
        ) }
        val products = root.getJSONArray("products").objects().map { item -> ProductEntity(
            id = item.getString("id"), name = item.getString("name"), priceMinor = item.getLong("priceMinor"), categoryId = item.getString("categoryId"),
            description = item.nullableString("description"), brand = item.nullableString("brand"), barcode = item.nullableString("barcode"),
            sku = item.nullableString("sku"), unit = item.nullableString("unit"), packSize = item.nullableString("packSize"),
            notes = item.nullableString("notes"), imagePath = item.nullableString("imagePath"), createdAt = item.optLong("createdAt"),
            updatedAt = item.optLong("updatedAt"), favorite = item.optBoolean("favorite"),
        ) }
        val aliases = root.optJSONArray("aliases")?.objects().orEmpty().map { ProductAliasEntity(it.getString("productId"), it.getString("alias")) }
        val history = root.optJSONArray("priceHistory")?.objects().orEmpty().map { PriceHistoryEntity(
            id = it.getLong("id"), productId = it.getString("productId"), priceMinor = it.getLong("priceMinor"), changedAt = it.getLong("changedAt"),
        ) }
        return Snapshot(categories, products, aliases, history)
    }

    private fun validate(snapshot: Snapshot, imageNames: Set<String>) {
        val categoryIds = snapshot.categories.map { it.id }
        val productIds = snapshot.products.map { it.id }
        require(categoryIds.size == categoryIds.toSet().size && productIds.size == productIds.toSet().size) { "Backup contains duplicate record identifiers." }
        require(snapshot.categories.all { it.name.isNotBlank() && (it.parentId == null || it.parentId in categoryIds) }) { "Backup has invalid category relationships." }
        val byId = snapshot.categories.associateBy { it.id }
        val visited = mutableSetOf<String>()
        snapshot.categories.forEach { category ->
            if (category.id in visited) return@forEach
            val path = mutableSetOf<String>()
            var current: String? = category.id
            while (current != null && current !in visited) {
                require(path.add(current)) { "Backup category tree contains a cycle." }
                current = byId[current]?.parentId
            }
            visited += path
        }
        require(snapshot.products.all { it.name.isNotBlank() && it.priceMinor >= 0 && it.categoryId in categoryIds }) { "Backup contains an invalid product." }
        require(snapshot.aliases.all { it.productId in productIds && it.alias.isNotBlank() }) { "Backup contains an invalid product alias." }
        require(snapshot.aliases.map { it.productId to it.alias.lowercase() }.distinct().size == snapshot.aliases.size) { "Backup contains duplicate aliases." }
        require(snapshot.history.map { it.id }.distinct().size == snapshot.history.size) { "Backup contains duplicate price history identifiers." }
        require(snapshot.history.all { it.id > 0 && it.productId in productIds && it.priceMinor >= 0 && it.changedAt >= 0 }) { "Backup contains invalid price history." }
        require((snapshot.products.mapNotNull { it.imagePath } + snapshot.categories.mapNotNull { it.imagePath }).all { it in imageNames }) {
            "Backup is missing a referenced photo."
        }
    }

    private fun parentOrder(categories: List<CategoryEntity>): List<CategoryEntity> {
        val ordered = mutableListOf<CategoryEntity>()
        val byParent = categories.groupBy { it.parentId }
        val stack = ArrayDeque<CategoryEntity>().apply {
            byParent[null].orEmpty().asReversed().forEach { add(it) }
        }
        while (stack.isNotEmpty()) {
            val category = stack.removeLast()
            ordered += category
            byParent[category.id].orEmpty().asReversed().forEach { stack.add(it) }
        }
        require(ordered.size == categories.size) { "Category tree cannot be restored." }
        return ordered
    }

    private fun postOrder(categories: List<CategoryEntity>): List<String> {
        val byParent = categories.groupBy { it.parentId }
        val result = mutableListOf<String>()
        val stack = ArrayDeque<Pair<String, Boolean>>().apply {
            categories.filter { it.parentId == null }.forEach { add(it.id to false) }
        }
        val visited = mutableSetOf<String>()
        while (stack.isNotEmpty()) {
            val (id, expanded) = stack.removeLast()
            if (expanded) result += id else if (visited.add(id)) {
                stack.add(id to true)
                byParent[id].orEmpty().forEach { stack.add(it.id to false) }
            } else error("Existing category tree contains a cycle.")
        }
        require(result.size == categories.size) { "Existing category tree contains unreachable records." }
        return result
    }

    private fun put(zip: ZipOutputStream, name: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(name)); zip.write(bytes); zip.closeEntry()
    }

    private fun put(zip: ZipOutputStream, name: String, file: File) {
        zip.putNextEntry(ZipEntry(name))
        FileInputStream(file).use { input -> input.copyTo(zip, bufferSize = 32 * 1024) }
        zip.closeEntry()
    }

    private fun writeJournal(state: String, safety: File) {
        val temporary = File(context.noBackupFilesDir, "${marker.name}.part")
        temporary.delete()
        FileOutputStream(temporary).use { stream ->
            stream.write(JSONObject().put("state", state).put("safety", safety.absolutePath).toString().toByteArray(Charsets.UTF_8))
            stream.fd.sync()
        }
        if (state == "pending") {
            check(temporary.renameTo(marker)) { "Couldn't create the restore recovery marker." }
        } else {
            try {
                Files.move(temporary.toPath(), marker.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: Exception) {
                Files.move(temporary.toPath(), marker.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        }
    }

    private fun journalSafetyFile(): File? = runCatching {
        val safety = File(JSONObject(marker.readText()).getString("safety")).canonicalFile
        val privateDirectory = context.noBackupFilesDir.canonicalFile
        require(safety.parentFile == privateDirectory && safety.name.startsWith("catalogue-safety-") && safety.extension == "zip")
        safety
    }.getOrNull()

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(32 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
    private fun imageSampleSize(width: Int, height: Int, maxSide: Int): Int {
        var sample = 1
        while (width / sample > maxSide || height / sample > maxSide) sample *= 2
        return sample
    }
    private fun isSafeFileName(name: String): Boolean = name.isNotBlank() && name == File(name).name && name.matches(Regex("[A-Za-z0-9._-]{1,180}")) && name != "." && name != ".."
    private fun String?.json(): Any = this ?: JSONObject.NULL
    private fun JSONObject.nullableString(key: String): String? = if (isNull(key)) null else getString(key)
    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

    private companion object {
        const val FORMAT_VERSION = 1
        const val MAX_ARCHIVE_ENTRIES = 100_002
        const val MAX_IMAGE_BYTES = 50 * 1024 * 1024
        const val MAX_MANIFEST_BYTES = 10 * 1024 * 1024
        const val MAX_CATALOGUE_BYTES = 100 * 1024 * 1024
        const val MAX_BACKUP_BYTES = 1024L * 1024 * 1024
        const val MAX_IMAGE_DIMENSION = 12000
    }
}
