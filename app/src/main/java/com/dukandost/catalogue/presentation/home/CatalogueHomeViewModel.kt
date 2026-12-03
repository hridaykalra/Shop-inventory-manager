package com.dukandost.catalogue.presentation.home

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.net.Uri
import com.dukandost.catalogue.backup.BackupSummary
import com.dukandost.catalogue.backup.CatalogueBackupService
import com.dukandost.catalogue.backup.PreparedCatalogueRestore
import com.dukandost.catalogue.core.images.ProductImageStore
import com.dukandost.catalogue.data.database.CategoryEntity
import com.dukandost.catalogue.data.database.ProductEntity
import com.dukandost.catalogue.data.database.PriceHistoryEntity
import com.dukandost.catalogue.domain.CatalogueRepository
import com.dukandost.catalogue.domain.EditMode
import com.dukandost.catalogue.presentation.theme.AppThemeMode
import com.dukandost.catalogue.presentation.theme.ThemeSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged

data class CatalogueHomeState(
    val categories: List<CategoryEntity> = emptyList(),
    val allCategories: List<CategoryEntity> = emptyList(),
    val breadcrumbs: List<CategoryEntity> = emptyList(),
    val query: String = "",
    val selectedCategoryId: String? = null,
    val editMode: Boolean = false,
    val error: String? = null,
)

data class BackupUiState(
    val busy: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val pendingRestore: BackupSummary? = null,
)

private data class CatalogueBase(
    val categories: List<CategoryEntity>,
    val query: String,
)

@OptIn(FlowPreview::class)
@HiltViewModel
class CatalogueHomeViewModel @Inject constructor(
    private val repository: CatalogueRepository,
    private val editMode: EditMode,
    private val imageStore: ProductImageStore,
    private val backupService: CatalogueBackupService,
    private val themeSettings: ThemeSettings,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val selectedCategory = MutableStateFlow<String?>(null)
    private val error = MutableStateFlow<String?>(null)
    private val mutableBackupState = MutableStateFlow(BackupUiState())
    val backupState: StateFlow<BackupUiState> = mutableBackupState.asStateFlow()
    val themeMode: StateFlow<AppThemeMode> = themeSettings.mode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppThemeMode.SYSTEM)
    private var preparedRestore: PreparedCatalogueRestore? = null
    private val base = combine(repository.observeAllCategories(), query) { categories, typed -> CatalogueBase(categories, typed) }
    val pagedProducts = combine(selectedCategory, query.debounce(250)) { categoryId, typed ->
        (if (typed.isBlank()) categoryId else null) to typed.trim()
    }
        .distinctUntilChanged()
        .flatMapLatest { (categoryId, typed) -> repository.pagedProducts(categoryId, typed) }

    val state: StateFlow<CatalogueHomeState> = combine(
        base, selectedCategory, editMode.enabled, error,
    ) { data, selected, editable, failure ->
        val categories = data.categories
        val typed = data.query
        val byId = categories.associateBy { it.id }
        val trail = buildList {
            var current = selected?.let(byId::get)
            val chain = mutableListOf<CategoryEntity>()
            val seen = mutableSetOf<String>()
            while (current != null && seen.add(current.id)) {
                chain += current
                current = current.parentId?.let(byId::get)
            }
            addAll(chain.asReversed())
        }
        CatalogueHomeState(
            categories = if (typed.isBlank()) categories.filter { it.parentId == selected && (!it.hidden || editable) }
                else categories.filter { it.name.contains(typed, ignoreCase = true) && (!it.hidden || editable) },
            allCategories = categories,
            breadcrumbs = trail,
            query = typed,
            selectedCategoryId = selected,
            editMode = editable,
            error = failure,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CatalogueHomeState())

    fun setQuery(value: String) { query.value = value }
    fun openCategory(id: String?) { query.value = ""; selectedCategory.value = id }
    fun setEditMode(enabled: Boolean) { editMode.setEnabled(enabled) }
    fun setThemeMode(mode: AppThemeMode) { viewModelScope.launch { themeSettings.setMode(mode) } }
    fun clearError() { error.value = null }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            mutableBackupState.value = BackupUiState(busy = true)
            runCatching {
                val output = requireNotNull(context.contentResolver.openOutputStream(uri)) { "Couldn't create the backup file." }
                backupService.export(output)
            }.onSuccess { mutableBackupState.value = BackupUiState(message = "Catalogue backup created.") }
                .onFailure { mutableBackupState.value = BackupUiState(error = it.message ?: "Backup couldn't be created.") }
        }
    }

    fun prepareBackupRestore(uri: Uri) {
        viewModelScope.launch {
            mutableBackupState.value = BackupUiState(busy = true)
            runCatching {
                val input = requireNotNull(context.contentResolver.openInputStream(uri)) { "Couldn't open that backup file." }
                backupService.prepareRestore(input)
            }.onSuccess { prepared ->
                preparedRestore?.let(backupService::discard)
                preparedRestore = prepared
                mutableBackupState.value = BackupUiState(pendingRestore = prepared.summary)
            }.onFailure { mutableBackupState.value = BackupUiState(error = it.message ?: "Backup couldn't be validated.") }
        }
    }

    fun confirmBackupRestore() {
        val staged = preparedRestore ?: return
        editMode.setEnabled(false)
        viewModelScope.launch {
            mutableBackupState.value = BackupUiState(busy = true)
            runCatching { backupService.restore(staged) }
                .onSuccess {
                    selectedCategory.value = null
                    query.value = ""
                    mutableBackupState.value = BackupUiState(message = "Catalogue replaced from backup.")
                }
                .onFailure { mutableBackupState.value = BackupUiState(error = it.message ?: "Catalogue couldn't be restored.") }
            preparedRestore = null
        }
    }

    fun cancelBackupRestore() {
        preparedRestore?.let(backupService::discard)
        preparedRestore = null
        mutableBackupState.value = BackupUiState(message = "Restore cancelled.")
    }

    fun createCategory(name: String, parentId: String?) = runOperation {
        repository.createCategory(name, parentId)
    }

    fun saveProduct(product: ProductEntity, aliases: List<String>? = null) {
        runOperation {
            imageStore.exclusive {
                val previous = repository.getProduct(product.id)
                try {
                    if (previous != null) repository.updateProduct(product, aliases) else repository.createProduct(product, aliases.orEmpty())
                    if (previous?.imagePath != product.imagePath) imageStore.deleteLocked(previous?.imagePath)
                } catch (failure: Exception) {
                    if (previous?.imagePath != product.imagePath) imageStore.deleteLocked(product.imagePath)
                    throw failure
                }
            }
        }
    }

    fun deleteProduct(id: String) = runOperation {
        imageStore.exclusive {
            val imagePath = repository.getProduct(id)?.imagePath
            repository.deleteProduct(id)
            imageStore.deleteLocked(imagePath)
        }
    }

    fun renameCategory(id: String, name: String) = runOperation { repository.renameCategory(id, name) }
    fun setCategoryHidden(id: String, hidden: Boolean) = runOperation { repository.setCategoryHidden(id, hidden) }
    fun moveCategory(id: String, parentId: String?) = runOperation { repository.moveCategory(id, parentId) }
    fun reorderCategory(id: String, direction: Int) = runOperation { repository.reorderCategory(id, direction) }
    fun deleteCategory(id: String, strategy: com.dukandost.catalogue.domain.CategoryDeletionStrategy) = runOperation {
        val categories = state.value.allCategories
        val selected = selectedCategory.value
        val target = categories.firstOrNull { it.id == id }
        val deleting = descendantIds(id, categories)
        repository.deleteCategory(id, strategy)
        if (selected != null && selected in deleting) selectedCategory.value = target?.parentId
    }

    fun importImage(uri: Uri, onComplete: (String?) -> Unit) {
        viewModelScope.launch {
            val result = runCatching { imageStore.importImage(uri) }
            if (result.isFailure) error.value = result.exceptionOrNull()?.message ?: "Couldn't import photo."
            onComplete(result.getOrNull())
        }
    }

    fun importBitmap(bitmap: Bitmap, onComplete: (String?) -> Unit) {
        viewModelScope.launch {
            val result = runCatching { imageStore.importBitmap(bitmap) }
            if (result.isFailure) error.value = result.exceptionOrNull()?.message ?: "Couldn't save the camera photo."
            onComplete(result.getOrNull())
        }
    }

    fun loadAliases(productId: String, onLoaded: (List<String>) -> Unit) {
        viewModelScope.launch { onLoaded(runCatching { repository.getAliases(productId) }.getOrDefault(emptyList())) }
    }

    fun loadPriceHistory(productId: String, onLoaded: (List<PriceHistoryEntity>) -> Unit) {
        viewModelScope.launch { onLoaded(runCatching { repository.getPriceHistory(productId) }.getOrDefault(emptyList())) }
    }

    fun discardImage(path: String?) { viewModelScope.launch { imageStore.delete(path) } }

    private fun runOperation(operation: suspend () -> Unit) {
        viewModelScope.launch {
            try { operation(); error.value = null }
            catch (failure: Exception) { error.value = failure.message ?: "Couldn't update the catalogue." }
        }
    }

    private fun descendantIds(root: String, categories: List<CategoryEntity>): Set<String> {
        val children = categories.groupBy { it.parentId }
        val result = mutableSetOf(root)
        val stack = ArrayDeque<String>().apply { add(root) }
        while (stack.isNotEmpty()) {
            children[stack.removeLast()].orEmpty().forEach { if (result.add(it.id)) stack.add(it.id) }
        }
        return result
    }
}
