package com.dukandost.catalogue.presentation.home

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import android.graphics.Bitmap
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.LoadState
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.dukandost.catalogue.data.database.CategoryEntity
import com.dukandost.catalogue.data.database.ProductEntity
import com.dukandost.catalogue.data.database.PriceHistoryEntity
import com.dukandost.catalogue.domain.CategoryDeletionStrategy
import com.dukandost.catalogue.presentation.theme.AppThemeMode
import java.math.BigDecimal
import java.text.NumberFormat
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogueHomeScreen(viewModel: CatalogueHomeViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val products = viewModel.pagedProducts.collectAsLazyPagingItems()
    val backupState by viewModel.backupState.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val currentEntry by navController.currentBackStackEntryAsState()
    val settingsOpen = currentEntry?.destination?.route == "settings"
    var choosingProductCategory by remember { mutableStateOf(false) }
    var addingCategory by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var detailsProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var viewingPhoto by remember { mutableStateOf<ProductEntity?>(null) }
    var renamingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var movingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var deletingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var removingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var productPriceHistory by remember { mutableStateOf<List<PriceHistoryEntity>>(emptyList()) }
    val categoriesById = remember(state.allCategories) { state.allCategories.associateBy { it.id } }
    BackHandler(enabled = !settingsOpen && (state.query.isNotEmpty() || state.selectedCategoryId != null)) {
        if (state.query.isNotEmpty()) viewModel.setQuery("")
        else viewModel.openCategory(state.breadcrumbs.dropLast(1).lastOrNull()?.id)
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) viewModel.exportBackup(uri)
    }
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.prepareBackupRestore(uri)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (!settingsOpen && state.selectedCategoryId != null && state.query.isBlank()) {
                        IconButton(onClick = { viewModel.openCategory(state.breadcrumbs.dropLast(1).lastOrNull()?.id) }) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Back to parent category")
                        }
                    }
                },
                title = {
                    Column {
                        Text(if (settingsOpen) "Settings" else state.breadcrumbs.lastOrNull()?.name ?: "Dukaan Saathi", fontWeight = FontWeight.Bold)
                        if (!settingsOpen) Text("Your shop catalogue", style = MaterialTheme.typography.labelMedium)
                    }
                },
            )
        },
        floatingActionButton = {
            if (state.editMode && !settingsOpen && state.allCategories.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = {
                        val categoryId = state.selectedCategoryId ?: state.allCategories.singleOrNull()?.id
                        if (categoryId == null) choosingProductCategory = true
                        else editingProduct = ProductEntity(name = "", priceMinor = 0, categoryId = categoryId)
                    },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("Add product") },
                )
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = !settingsOpen, onClick = {
                    if (settingsOpen && !navController.popBackStack("catalogue", inclusive = false)) navController.navigate("catalogue") { launchSingleTop = true }
                }, icon = { Icon(Icons.Rounded.Home, contentDescription = null) }, label = { Text("Catalogue") })
                NavigationBarItem(selected = settingsOpen, onClick = {
                    if (!settingsOpen) navController.navigate("settings") { launchSingleTop = true }
                }, icon = { Icon(Icons.Rounded.Settings, contentDescription = null) }, label = { Text("Settings") })
            }
        },
    ) { padding ->
        NavHost(navController = navController, startDestination = "catalogue", modifier = Modifier.fillMaxSize().padding(padding)) {
            composable("catalogue") {
                Column(Modifier.fillMaxSize()) {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = viewModel::setQuery,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        placeholder = { Text("Search") },
                        trailingIcon = {
                            if (state.query.isNotEmpty()) IconButton(onClick = { viewModel.setQuery("") }) {
                                Icon(androidx.compose.material.icons.Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                    )
                    if (state.error != null) {
                        Text(state.error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp))
                    }
                    Row(Modifier.fillMaxSize()) {
                        if (state.query.isBlank()) {
                            Column(Modifier.width(92.dp).fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .35f))) {
                                if (state.editMode) TextButton(onClick = { addingCategory = true }, modifier = Modifier.fillMaxWidth()) { Text("+ Add") }
                                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    item(key = "all") { SidebarCategory("All", selected = state.selectedCategoryId == null, image = null) { viewModel.openCategory(null) } }
                                    items(state.allCategories.filter { !it.hidden || state.editMode }, key = { it.id }) { category ->
                                        CategoryNavItem(
                                            category = category,
                                            selected = category.id == state.selectedCategoryId,
                                            level = categoryDepth(category.id, categoriesById),
                                            canEdit = state.editMode,
                                            onOpen = { viewModel.openCategory(category.id) },
                                            onRename = { renamingCategory = category },
                                            onHide = { viewModel.setCategoryHidden(category.id, !category.hidden) },
                                            onMoveUp = { viewModel.reorderCategory(category.id, -1) },
                                            onMoveDown = { viewModel.reorderCategory(category.id, 1) },
                                            onMove = { movingCategory = category },
                                            onDelete = { deletingCategory = category },
                                        )
                                    }
                                }
                            }
                        }
                        Column(Modifier.weight(1f).fillMaxSize().padding(horizontal = 10.dp)) {
                            Text(
                                if (state.query.isNotBlank()) "Search results" else if (state.selectedCategoryId == null) "All products" else "Products",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
                            )
                            if (products.itemCount == 0 && products.loadState.refresh is LoadState.Loading) {
                                androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally).padding(24.dp))
                            } else if (products.itemCount == 0 && products.loadState.refresh is LoadState.Error) {
                                Text("Catalogue couldn't be loaded. Check your device storage and try again.", color = MaterialTheme.colorScheme.error)
                            } else if (products.itemCount == 0) {
                                if (state.query.isNotBlank()) {
                                    Text("No matching products", style = MaterialTheme.typography.titleMedium)
                                    Text("Try another name, brand, or category.")
                                } else EmptyCatalogue(canEdit = state.editMode, hasCategories = state.allCategories.isNotEmpty())
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(2),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    items(
                                        count = products.itemCount,
                                        key = { index -> products.peek(index)?.id ?: "pending-$index" },
                                    ) { index ->
                                        products[index]?.let { product ->
                                            ProductCard(
                                                product = product,
                                                categoryName = categoriesById[product.categoryId]?.name.orEmpty(),
                                                onClick = {
                                                    if (state.editMode) editingProduct = product
                                                    else {
                                                        detailsProduct = product
                                                        viewModel.loadPriceHistory(product.id) { productPriceHistory = it }
                                                    }
                                                },
                                                onPhotoClick = { if (product.imagePath != null) viewingPhoto = product },
                                                onLongClick = if (state.editMode) ({ removingProduct = product }) else null,
                                            )
                                        }
                                    }
                                }
                                if (products.loadState.append is LoadState.Error) TextButton(onClick = products::retry) { Text("Couldn't load more. Retry") }
                            }
                        }
                    }
                }
            }
            composable("settings") {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                    BackupSettingsScreen(
                        state = backupState,
                        editMode = state.editMode,
                        onEditModeChange = viewModel::setEditMode,
                        themeMode = themeMode,
                        onThemeModeChange = viewModel::setThemeMode,
                        onExport = { exportPicker.launch("dukaan-saathi-backup.zip") },
                        onRestore = { restorePicker.launch(arrayOf("application/zip", "application/octet-stream")) },
                    )
                }
            }
        }
    }

    if (choosingProductCategory) AlertDialog(
        onDismissRequest = { choosingProductCategory = false },
        title = { Text("Add product to…") },
        text = {
            LazyColumn(Modifier.heightIn(max = 340.dp)) {
                items(state.allCategories, key = { it.id }) { category ->
                    TextButton(onClick = {
                        choosingProductCategory = false
                        editingProduct = ProductEntity(name = "", priceMinor = 0, categoryId = category.id)
                    }) { Text(categoryPath(category, categoriesById)) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { choosingProductCategory = false }) { Text("Cancel") } },
    )
    if (addingCategory) CategoryDialog(
        onDismiss = { addingCategory = false },
        onSave = { name -> viewModel.createCategory(name, state.selectedCategoryId); addingCategory = false },
    )
    renamingCategory?.let { category -> CategoryDialog(
        initialName = category.name,
        title = "Rename category",
        onDismiss = { renamingCategory = null },
        onSave = { name -> viewModel.renameCategory(category.id, name); renamingCategory = null },
    ) }
    movingCategory?.let { category -> MoveCategoryDialog(
        category = category,
        allCategories = state.allCategories,
        onDismiss = { movingCategory = null },
        onMove = { parentId -> viewModel.moveCategory(category.id, parentId); movingCategory = null },
    ) }
    deletingCategory?.let { category -> DeleteCategoryDialog(
        category = category,
        allCategories = state.allCategories,
        onDismiss = { deletingCategory = null },
        onMoveContents = { destination -> viewModel.deleteCategory(category.id, CategoryDeletionStrategy.MoveContentsTo(destination)); deletingCategory = null },
        onDeleteBranch = { viewModel.deleteCategory(category.id, CategoryDeletionStrategy.DeleteSubtree); deletingCategory = null },
    ) }
    editingProduct?.let { product -> ProductDialog(
        product = product,
        categories = state.allCategories,
        onDismiss = { editingProduct = null },
        onSave = { updated, aliases -> viewModel.saveProduct(updated, aliases); editingProduct = null },
        onDelete = { viewModel.deleteProduct(product.id); editingProduct = null },
        onImportPhoto = viewModel::importImage,
        onImportBitmap = viewModel::importBitmap,
        onLoadAliases = viewModel::loadAliases,
        onDiscardPhoto = viewModel::discardImage,
    ) }
    removingProduct?.let { product -> AlertDialog(
        onDismissRequest = { removingProduct = null },
        title = { Text("Remove ${product.name}?") },
        text = { Text("This will delete the item from your catalogue.") },
        confirmButton = { TextButton(onClick = { viewModel.deleteProduct(product.id); removingProduct = null }) { Text("Remove") } },
        dismissButton = { TextButton(onClick = { removingProduct = null }) { Text("Cancel") } },
    ) }
    detailsProduct?.let { product -> AlertDialog(
        onDismissRequest = { detailsProduct = null },
        title = { Text(product.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(money(product.priceMinor), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                product.brand?.let { Text("Brand: $it") }
                product.packSize?.let { Text("Pack size: $it ${product.unit.orEmpty()}") }
                product.barcode?.let { Text("Barcode: $it") }
                product.sku?.let { Text("SKU: $it") }
                product.description?.let { Text(it) }
                Text(categoriesById[product.categoryId]?.name.orEmpty())
                if (product.favorite) Text("★ Favorite")
                if (productPriceHistory.isNotEmpty()) {
                    Text("Price history", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    productPriceHistory.take(8).forEach { item ->
                        Text("${money(item.priceMinor)} · ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(item.changedAt))}")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { detailsProduct = null }) { Text("Close") } },
    ) }
    viewingPhoto?.let { product -> PhotoViewer(product = product, onDismiss = { viewingPhoto = null }) }
    backupState.pendingRestore?.let { summary -> AlertDialog(
        onDismissRequest = viewModel::cancelBackupRestore,
        title = { Text("Replace this catalogue?") },
        text = { Text("The selected backup contains ${summary.products} products, ${summary.categories} categories, and ${summary.images} photos. The current catalogue will be completely replaced. A safety copy will be made first.") },
        confirmButton = { TextButton(onClick = viewModel::confirmBackupRestore) { Text("Replace catalogue") } },
        dismissButton = { TextButton(onClick = viewModel::cancelBackupRestore) { Text("Cancel") } },
    ) }
}

@Composable
private fun BackupSettingsScreen(
    state: BackupUiState,
    editMode: Boolean,
    onEditModeChange: (Boolean) -> Unit,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onExport: () -> Unit,
    onRestore: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(shape = RoundedCornerShape(18.dp)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Edit Mode · ${if (editMode) "ON" else "OFF"}", fontWeight = FontWeight.SemiBold)
                    Text("Turn on to add, change, or remove products and categories.", style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = editMode, enabled = !state.busy, onCheckedChange = onEditModeChange)
            }
        }
        Text("Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Column {
            AppThemeMode.entries.forEach { mode ->
                Row(
                    Modifier.fillMaxWidth().clickable { onThemeModeChange(mode) }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.RadioButton(selected = themeMode == mode, onClick = { onThemeModeChange(mode) })
                    Text(when (mode) { AppThemeMode.SYSTEM -> "System default"; AppThemeMode.LIGHT -> "Light mode"; AppThemeMode.DARK -> "Dark mode" })
                }
            }
        }
        Text("Your catalogue stays on this device unless you choose to create or restore a backup.")
        Text("Catalogue backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text("Export products, categories, price history, aliases, and photos to one portable ZIP file. Restore replaces the full catalogue after validation.")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(enabled = !state.busy, onClick = onExport) { Text("Create backup") }
            TextButton(enabled = !state.busy, onClick = onRestore) { Text("Restore backup") }
        }
        if (state.busy) Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Text("  Working with catalogue data…")
        }
        state.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun SidebarCategory(name: String, selected: Boolean, image: String?, level: Int = 0, onManage: (() -> Unit)? = null, onClick: () -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxWidth().padding(start = (level * 4).dp).background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = .12f) else MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp)).combinedClickable(onClick = onClick, onLongClick = onManage, onLongClickLabel = "Manage category").padding(vertical = 10.dp, horizontal = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (image != null) AsyncImage(
            model = java.io.File(context.filesDir, "product-images/${java.io.File(image).name}"),
            contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(46.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(50.dp)),
        ) else Icon(Icons.Rounded.Category, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(46.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(50.dp)).padding(11.dp))
        Text(name, style = MaterialTheme.typography.labelSmall, maxLines = 2, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun EmptyCatalogue(canEdit: Boolean, hasCategories: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(42.dp))
        Spacer(Modifier.height(12.dp))
        Text("Nothing on this shelf yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            when {
                !canEdit -> "Enable Edit Mode in Settings to add items."
                hasCategories -> "Tap Add product to stock this shelf."
                else -> "Tap + Add in the sidebar to create your first category."
            },
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun ProductCard(product: ProductEntity, categoryName: String, onClick: () -> Unit, onPhotoClick: () -> Unit, onLongClick: (() -> Unit)?) {
    val context = LocalContext.current
    Card(
        modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = "Remove item"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(10.dp)) {
            if (product.imagePath != null) {
                AsyncImage(
                    model = java.io.File(context.filesDir, "product-images/${java.io.File(product.imagePath).name}"),
                    contentDescription = "View photo of ${product.name}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(110.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)).combinedClickable(onClick = onPhotoClick, onLongClick = onLongClick, onLongClickLabel = "Remove item"),
                )
            } else Box(
                Modifier.fillMaxWidth().height(110.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Inventory2, contentDescription = "No product photo", tint = MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.height(10.dp))
            Text(product.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2)
            if (product.unit != null || product.packSize != null) Text(listOfNotNull(product.packSize, product.unit).joinToString(" "), style = MaterialTheme.typography.bodySmall)
            Text(money(product.priceMinor), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            if (categoryName.isNotBlank()) Text(categoryName, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun CategoryDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    initialName: String = "",
    title: String = "New category",
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Category name") }, singleLine = true) },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(name.trim()) }) { Text(if (title.startsWith("Rename")) "Save" else "Create") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun CategoryNavItem(
    category: CategoryEntity,
    selected: Boolean,
    level: Int,
    canEdit: Boolean,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onHide: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
) {
    var expanded by remember(category.id) { mutableStateOf(false) }
    Box {
        SidebarCategory(category.name, selected, category.imagePath, level,
            onManage = if (canEdit) ({ expanded = true }) else null, onClick = onOpen)
        if (canEdit) {
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(text = { Text("Rename") }, onClick = { expanded = false; onRename() })
                DropdownMenuItem(text = { Text(if (category.hidden) "Show in navigation" else "Hide from navigation") }, onClick = { expanded = false; onHide() })
                DropdownMenuItem(text = { Text("Move up") }, onClick = { expanded = false; onMoveUp() })
                DropdownMenuItem(text = { Text("Move down") }, onClick = { expanded = false; onMoveDown() })
                DropdownMenuItem(text = { Text("Move to another parent") }, onClick = { expanded = false; onMove() })
                DropdownMenuItem(text = { Text("Delete…") }, onClick = { expanded = false; onDelete() })
            }
        }
    }
}

@Composable
private fun MoveCategoryDialog(
    category: CategoryEntity,
    allCategories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onMove: (String?) -> Unit,
) {
    val blocked = remember(category.id, allCategories) { subtreeIds(category.id, allCategories) }
    val categoriesById = remember(allCategories) { allCategories.associateBy { it.id } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move ${category.name}") },
        text = {
            Column {
                Text("Choose a new parent category, or move it to the top level.")
                TextButton(onClick = { onMove(null) }) { Text("Top level") }
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    items(allCategories.filter { it.id !in blocked }, key = { it.id }) { target ->
                        TextButton(onClick = { onMove(target.id) }) { Text(categoryPath(target, categoriesById)) }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun DeleteCategoryDialog(
    category: CategoryEntity,
    allCategories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onMoveContents: (String) -> Unit,
    onDeleteBranch: () -> Unit,
) {
    val blocked = remember(category.id, allCategories) { subtreeIds(category.id, allCategories) }
    val categoriesById = remember(allCategories) { allCategories.associateBy { it.id } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete ${category.name}?") },
        text = {
            Column {
                Text("Choose where its products and subcategories go, or explicitly delete the whole branch and its products.")
                LazyColumn(Modifier.heightIn(max = 260.dp)) {
                    items(allCategories.filter { it.id !in blocked }, key = { it.id }) { target ->
                        TextButton(onClick = { onMoveContents(target.id) }) { Text("Move contents to ${categoryPath(target, categoriesById)}") }
                    }
                }
                TextButton(onClick = onDeleteBranch) { Text("Delete branch and its products", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun subtreeIds(root: String, categories: List<CategoryEntity>): Set<String> {
    val children = categories.groupBy { it.parentId }
    val seen = mutableSetOf(root)
    val stack = ArrayDeque<String>().apply { add(root) }
    while (stack.isNotEmpty()) children[stack.removeLast()].orEmpty().forEach { if (seen.add(it.id)) stack.add(it.id) }
    return seen
}

private fun categoryDepth(id: String, byId: Map<String, CategoryEntity>): Int {
    var depth = 0
    var current = byId[id]
    val visited = mutableSetOf<String>()
    while (current?.parentId != null && visited.add(current.id)) {
        depth++
        current = byId[current.parentId]
    }
    return depth.coerceAtMost(5)
}

private fun categoryPath(category: CategoryEntity, byId: Map<String, CategoryEntity>): String {
    val names = mutableListOf<String>()
    val visited = mutableSetOf<String>()
    var current: CategoryEntity? = category
    while (current != null && visited.add(current.id)) {
        names += current.name
        current = current.parentId?.let(byId::get)
    }
    return names.asReversed().joinToString(" › ")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductDialog(
    product: ProductEntity,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (ProductEntity, List<String>) -> Unit,
    onDelete: () -> Unit,
    onImportPhoto: (Uri, (String?) -> Unit) -> Unit,
    onImportBitmap: (Bitmap, (String?) -> Unit) -> Unit,
    onLoadAliases: (String, (List<String>) -> Unit) -> Unit,
    onDiscardPhoto: (String?) -> Unit,
) {
    val context = LocalContext.current
    var name by remember(product.id) { mutableStateOf(product.name) }
    var price by remember(product.id) { mutableStateOf(if (product.name.isBlank()) "" else BigDecimal.valueOf(product.priceMinor, 2).toPlainString()) }
    var description by remember(product.id) { mutableStateOf(product.description.orEmpty()) }
    var notes by remember(product.id) { mutableStateOf(product.notes.orEmpty()) }
    var brand by remember(product.id) { mutableStateOf(product.brand.orEmpty()) }
    var barcode by remember(product.id) { mutableStateOf(product.barcode.orEmpty()) }
    var sku by remember(product.id) { mutableStateOf(product.sku.orEmpty()) }
    var unit by remember(product.id) { mutableStateOf(product.unit.orEmpty()) }
    var packSize by remember(product.id) { mutableStateOf(product.packSize.orEmpty()) }
    var aliasesText by remember(product.id) { mutableStateOf("") }
    var aliasesLoaded by remember(product.id) { mutableStateOf(product.name.isBlank()) }
    var selectedCategory by remember(product.id) { mutableStateOf(categories.firstOrNull { it.id == product.categoryId } ?: categories.firstOrNull()) }
    var expanded by remember { mutableStateOf(false) }
    var categoryQuery by remember { mutableStateOf("") }
    var imagePath by remember(product.id) { mutableStateOf(product.imagePath) }
    var photoError by remember(product.id) { mutableStateOf<String?>(null) }
    var favorite by remember(product.id) { mutableStateOf(product.favorite) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    val minor = remember(price) {
        price.trim().takeIf { it.matches(Regex("[0-9]+([.][0-9]{0,2})?|[.][0-9]{1,2}")) }
            ?.toBigDecimalOrNull()?.let { runCatching { it.movePointRight(2).longValueExact() }.getOrNull() }
    }
    var importing by remember(product.id) { mutableStateOf(false) }
    val cancel = { if (imagePath != product.imagePath) onDiscardPhoto(imagePath); onDismiss() }
    val acceptPhoto: (String?) -> Unit = { path ->
        importing = false
        if (path == null) photoError = "Couldn't save the photo. Please try again."
        else {
            photoError = null
            if (imagePath != product.imagePath) onDiscardPhoto(imagePath)
            imagePath = path
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) { importing = true; onImportPhoto(uri, acceptPhoto) }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) { importing = true; onImportBitmap(bitmap, acceptPhoto) }
    }
    LaunchedEffect(product.id) { onLoadAliases(product.id) { aliasesText = it.joinToString("\n"); aliasesLoaded = true } }
    AlertDialog(
        onDismissRequest = { if (!importing) cancel() },
        title = { Text(if (product.name.isBlank()) "Add product" else "Edit product") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Product name") }, singleLine = true)
                OutlinedTextField(price, { price = it }, isError = price.isNotEmpty() && minor == null, supportingText = if (price.isNotEmpty() && minor == null) ({ Text("Enter a price with up to two decimal places.") }) else null, label = { Text("Price (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                val isNewProduct = product.name.isBlank()
                if (!isNewProduct) {
                OutlinedTextField(description, { description = it }, label = { Text("Description (optional)") })
                OutlinedTextField(notes, { notes = it }, label = { Text("Private notes (optional)") })
                OutlinedTextField(brand, { brand = it }, label = { Text("Brand (optional)") }, singleLine = true)
                OutlinedTextField(barcode, { barcode = it }, label = { Text("Barcode (optional)") }, singleLine = true)
                OutlinedTextField(sku, { sku = it }, label = { Text("SKU (optional)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(unit, { unit = it }, modifier = Modifier.weight(1f), label = { Text("Unit") }, singleLine = true)
                    OutlinedTextField(packSize, { packSize = it }, modifier = Modifier.weight(1f), label = { Text("Pack size") }, singleLine = true)
                }
                OutlinedTextField(aliasesText, { aliasesText = it }, label = { Text("Search aliases (one per line)") }, minLines = 2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Favorite", modifier = Modifier.weight(1f))
                    Switch(checked = favorite, onCheckedChange = { favorite = it })
                }
                }
                Box(Modifier.fillMaxWidth().height(150.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp)).clickable(enabled = !importing) { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, contentAlignment = Alignment.Center) {
                    if (imagePath != null) AsyncImage(
                        model = java.io.File(context.filesDir, "product-images/${java.io.File(imagePath!!).name}"),
                        contentDescription = "Product photo preview", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                    ) else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Tap to choose a product photo")
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextButton(enabled = !importing, onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Text(" Choose photo")
                    }
                    TextButton(enabled = !importing, onClick = {
                        try { camera.launch(null) } catch (_: android.content.ActivityNotFoundException) { photoError = "No camera app available. Choose a photo instead." }
                    }) {
                        Icon(Icons.Rounded.PhotoCamera, contentDescription = null)
                        Text(" Take photo")
                    }
                }
                if (importing) Text("Saving photo…")
                photoError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (imagePath != null) TextButton(onClick = { if (imagePath != product.imagePath) onDiscardPhoto(imagePath); imagePath = null }) { Text("Remove photo") }
                if (!isNewProduct) ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = if (expanded) categoryQuery else selectedCategory?.name.orEmpty(),
                        onValueChange = { categoryQuery = it; expanded = true },
                        label = { Text("Category") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        categories.filter { it.name.contains(categoryQuery, ignoreCase = true) }.forEach { category ->
                                DropdownMenuItem(
                                    text = { Text(category.name) },
                                    onClick = { selectedCategory = category; categoryQuery = ""; expanded = false },
                                )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = aliasesLoaded && !importing && name.isNotBlank() && minor != null && selectedCategory != null, onClick = {
                if (name.isNotBlank() && minor != null && minor >= 0 && selectedCategory != null) {
                    onSave(
                        product.copy(
                            name = name.trim(), priceMinor = minor, categoryId = selectedCategory!!.id,
                            description = description.ifBlank { null }, brand = brand.ifBlank { null },
                            barcode = barcode.ifBlank { null }, sku = sku.ifBlank { null }, unit = unit.ifBlank { null },
                            packSize = packSize.ifBlank { null }, notes = notes.ifBlank { null }, imagePath = imagePath, favorite = favorite,
                        ),
                        aliasesText.lines().map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() },
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (product.name.isNotBlank()) TextButton(enabled = !importing, onClick = { showDeleteConfirmation = true }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                TextButton(enabled = !importing, onClick = cancel) { Text("Cancel") }
            }
        },
    )
    if (showDeleteConfirmation) AlertDialog(
        onDismissRequest = { showDeleteConfirmation = false },
        title = { Text("Delete ${product.name}?") },
        text = { Text("This removes the product and its price history from this catalogue.") },
        confirmButton = { TextButton(onClick = { showDeleteConfirmation = false; if (imagePath != product.imagePath) onDiscardPhoto(imagePath); onDelete() }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { showDeleteConfirmation = false }) { Text("Keep") } },
    )
}

@Composable
private fun PhotoViewer(product: ProductEntity, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var scale by remember(product.id) { mutableStateOf(1f) }
    var offsetX by remember(product.id) { mutableStateOf(0f) }
    var offsetY by remember(product.id) { mutableStateOf(0f) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black).pointerInput(product.id) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 5f)
                    offsetX += pan.x
                    offsetY += pan.y
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = java.io.File(context.filesDir, "product-images/${java.io.File(product.imagePath.orEmpty()).name}"),
                contentDescription = "Full-screen photo of ${product.name}",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale; translationX = offsetX; translationY = offsetY },
            )
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)) { Text("Close", color = androidx.compose.ui.graphics.Color.White) }
        }
    }
}

private fun money(minor: Long): String = NumberFormat.getCurrencyInstance(Locale("en", "IN")).format(BigDecimal.valueOf(minor, 2))
