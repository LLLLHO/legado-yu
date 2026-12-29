package io.legado.app.ui.config

import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.databinding.ActivityThemeManageBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.AppearanceKitManager
import io.legado.app.help.config.ShelfHeaderCollectionManager
import io.legado.app.lib.theme.composeActionRadius
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.main.bookshelf.ShelfHeaderDisplayState
import io.legado.app.ui.widget.compose.AppManagementCard
import io.legado.app.ui.widget.compose.AppListSpacing
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppManagementMoreActionButton
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.AppManagementSearchBar
import io.legado.app.ui.widget.compose.AppManagementSearchEmptyHint
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.utils.externalFiles
import io.legado.app.utils.getFile
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/** 阅读YU：书架头图图集管理，与封面图集一样按「一套一套」导入与管理，跟随应用主题。 */
class ShelfHeaderManageActivity : BaseActivity<ActivityThemeManageBinding>() {

    companion object {
        const val EXTRA_COLLECTION_ID = "shelf_header_collection_id"
        const val EXTRA_IS_NIGHT = "shelf_header_is_night"
    }

    override val binding: ActivityThemeManageBinding by lazy {
        ActivityThemeManageBinding.inflate(layoutInflater)
    }

    /** 带 EXTRA_COLLECTION_ID 启动时为独立的图集详情 Activity，走系统 Activity 转场。 */
    private val detailMode: Boolean get() = intent.hasExtra(EXTRA_COLLECTION_ID)
    private val detailCollectionId: String? get() = intent.getStringExtra(EXTRA_COLLECTION_ID)

    private var isNight by mutableStateOf(false)
    private var collections by mutableStateOf<List<ShelfHeaderCollectionManager.Collection>>(emptyList())
    private var selectedId by mutableStateOf<String?>(null)
    private var detail by mutableStateOf<ShelfHeaderCollectionManager.Collection?>(null)

    private val addImages = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNullOrEmpty()) return@registerForActivityResult
        val current = detail ?: return@registerForActivityResult
        lifecycleScope.launch {
            runCatching {
                detail = ShelfHeaderCollectionManager.addImages(
                    this@ShelfHeaderManageActivity, current, uris
                )
            }.onFailure { toastOnUi(it.localizedMessage) }
            loadCollections()
        }
    }

    private val importZip = registerForActivityResult(HandleFileContract()) {
        it.uri?.let(::importZipFile)
    }

    private val exportZip = registerForActivityResult(HandleFileContract()) {
        if (it.uri != null) toastOnUi(R.string.export_success)
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        binding.titleBar.title = "书架头图设置"
        binding.tabBar.visibility = View.GONE
        binding.tvSummary.visibility = View.GONE
        binding.recyclerView.visibility = View.GONE
        binding.btnAdd.visibility = View.GONE
        val composeView = ComposeView(this).apply {
            layoutParams = binding.recyclerView.layoutParams
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                ShelfHeaderManageScreen(
                    isNight = isNight,
                    detailMode = detailMode,
                    collections = collections,
                    selectedId = selectedId,
                    detail = detail,
                    onNightChange = { night ->
                        isNight = night
                        if (detailMode) {
                            intent.putExtra(EXTRA_IS_NIGHT, night)
                        }
                        loadCollections()
                    },
                    onCreate = ::showAddActions,
                    onOpenDetail = ::openDetail,
                    onSelect = ::selectCollection,
                    itemActions = ::collectionActions,
                    onAddImages = { addImages.launch("image/*") },
                    onRename = ::showRenameDialog,
                    onExport = ::exportCollection,
                    onDelete = ::confirmDeleteCollection,
                    onDeleteImage = ::confirmDeleteImage
                )
            }
        }
        binding.root.addView(composeView, binding.root.indexOfChild(binding.recyclerView))
        isNight = intent.getBooleanExtra(EXTRA_IS_NIGHT, AppConfig.isNightTheme)
        loadCollections()
    }

    private fun openDetail(collection: ShelfHeaderCollectionManager.Collection) {
        startActivity<ShelfHeaderManageActivity> {
            putExtra(EXTRA_COLLECTION_ID, collection.id)
            putExtra(EXTRA_IS_NIGHT, isNight)
        }
    }

    override fun onResume() {
        super.onResume()
        loadCollections()
    }

    private fun loadCollections() {
        lifecycleScope.launch {
            if (detailMode) {
                val id = detailCollectionId
                detail = withContext(Dispatchers.IO) {
                    ShelfHeaderCollectionManager.get(isNight, id)
                }
                selectedId = ShelfHeaderCollectionManager.selectedCollectionId(isNight)
                if (detail == null) finish()
            } else {
                val list = withContext(Dispatchers.IO) {
                    ShelfHeaderCollectionManager.load(isNight)
                }
                collections = list
                selectedId = ShelfHeaderCollectionManager.selectedCollectionId(isNight)
            }
        }
        // 任何图集/图片/选中变化都通知书架头图重读，返回书架立即生效
        ShelfHeaderDisplayState.notifyChanged()
    }

    private fun showAddActions() {
        showComposeChoiceListDialog(
            title = getString(R.string.cover_collection_add),
            labels = listOf("创建图集", "导入 ZIP")
        ) { index ->
            when (index) {
                0 -> showCreateDialog()
                1 -> selectImportZip()
            }
        }
    }

    private fun showCreateDialog() {
        showComposeTextInputDialog(
            title = "新建头图套",
            hint = "输入名称",
            onPositive = { name ->
                lifecycleScope.launch {
                    runCatching {
                        val created = ShelfHeaderCollectionManager.create(name, isNight)
                        if (!detailMode) detail = created
                    }.onFailure { toastOnUi(it.localizedMessage) }
                    loadCollections()
                }
            }
        )
    }

    private fun showRenameDialog(collection: ShelfHeaderCollectionManager.Collection) {
        showComposeTextInputDialog(
            title = "重命名",
            hint = "输入名称",
            initialValue = collection.name,
            onPositive = { name ->
                lifecycleScope.launch {
                    runCatching { ShelfHeaderCollectionManager.rename(collection, name) }
                        .onFailure { toastOnUi(it.localizedMessage) }
                    loadCollections()
                }
            }
        )
    }

    private fun collectionActions(
        collection: ShelfHeaderCollectionManager.Collection
    ): List<AppManagementMenuAction> {
        return listOf(
            AppManagementMenuAction(text = "设为当前") { selectCollection(collection) },
            AppManagementMenuAction(text = "重命名") { showRenameDialog(collection) },
            AppManagementMenuAction(text = "导出 ZIP") { exportCollection(collection) },
            AppManagementMenuAction(text = "删除", danger = true) { confirmDeleteCollection(collection) }
        )
    }

    private fun selectCollection(collection: ShelfHeaderCollectionManager.Collection) {
        ShelfHeaderCollectionManager.setSelected(isNight, collection.id)
        selectedId = collection.id
        lifecycleScope.launch {
            runCatching {
                AppearanceKitManager.syncCurrentShelfHeaderCollectionRef(isNight, collection)
            }
        }
        ShelfHeaderDisplayState.notifyChanged()
        toastOnUi("已设为当前${if (isNight) "夜间" else "日间"}书架头图")
    }

    private fun selectImportZip() {
        importZip.launch {
            mode = HandleFileContract.FILE
            title = "导入书架头图套"
            allowExtensions = arrayOf("zip")
        }
    }

    private fun importZipFile(uri: Uri) {
        lifecycleScope.launch {
            runCatching {
                val file = withContext(Dispatchers.IO) {
                    val dir = externalFiles.getFile("shelfHeaderCollectionImports").apply { mkdirs() }
                    val target = File(dir, "shelf_header_${System.currentTimeMillis()}.zip")
                    contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(target).use { output -> input.copyTo(output) }
                    }
                    target
                }
                ShelfHeaderCollectionManager.importZip(file, isNight)
            }.onFailure { toastOnUi(it.localizedMessage) }
            loadCollections()
        }
    }

    private fun exportCollection(collection: ShelfHeaderCollectionManager.Collection) {
        lifecycleScope.launch {
            runCatching { ShelfHeaderCollectionManager.exportZip(collection) }
                .onSuccess { zipFile ->
                    exportZip.launch {
                        mode = HandleFileContract.EXPORT
                        showUploadUrl = false
                        fileData = HandleFileContract.FileData(zipFile.name, zipFile, "application/zip")
                    }
                }
                .onFailure { toastOnUi(it.localizedMessage) }
        }
    }

    private fun confirmDeleteCollection(collection: ShelfHeaderCollectionManager.Collection) {
        showComposeConfirmDialog(
            title = "删除",
            message = "删除头图套「${collection.name}」？",
            positiveText = "删除",
            negativeText = "取消",
            dangerPositive = true,
            onPositive = {
                lifecycleScope.launch {
                    runCatching { ShelfHeaderCollectionManager.delete(collection) }
                        .onFailure { toastOnUi(it.localizedMessage) }
                    detail = null
                    if (detailMode) {
                        finish()
                    } else {
                        loadCollections()
                    }
                }
            }
        )
    }

    private fun confirmDeleteImage(imagePath: String) {
        val collection = detail ?: return
        showComposeConfirmDialog(
            title = "删除",
            message = "从本套中删除这张图片？",
            positiveText = "删除",
            negativeText = "取消",
            dangerPositive = true,
            onPositive = {
                lifecycleScope.launch {
                    runCatching {
                        detail = ShelfHeaderCollectionManager.deleteImage(collection, imagePath)
                    }.onFailure { toastOnUi(it.localizedMessage) }
                    loadCollections()
                }
            }
        )
    }
}

@Composable
private fun ShelfHeaderManageScreen(
    isNight: Boolean,
    detailMode: Boolean,
    collections: List<ShelfHeaderCollectionManager.Collection>,
    selectedId: String?,
    detail: ShelfHeaderCollectionManager.Collection?,
    onNightChange: (Boolean) -> Unit,
    onCreate: () -> Unit,
    onOpenDetail: (ShelfHeaderCollectionManager.Collection) -> Unit,
    onSelect: (ShelfHeaderCollectionManager.Collection) -> Unit,
    itemActions: (ShelfHeaderCollectionManager.Collection) -> List<AppManagementMenuAction>,
    onAddImages: () -> Unit,
    onRename: (ShelfHeaderCollectionManager.Collection) -> Unit,
    onExport: (ShelfHeaderCollectionManager.Collection) -> Unit,
    onDelete: (ShelfHeaderCollectionManager.Collection) -> Unit,
    onDeleteImage: (String) -> Unit
) {
    val context = LocalContext.current
    val palette = rememberAppManagementPalette()
    val actionRadius = palette.miuix.actionRadius ?: context.composeActionRadius()
    var dayQuery by rememberSaveable { mutableStateOf("") }
    var nightQuery by rememberSaveable { mutableStateOf("") }
    val query = if (isNight) nightQuery else dayQuery
    val onQueryChange: (String) -> Unit = { value ->
        if (isNight) nightQuery = value else dayQuery = value
    }
    val filtered = collections.filter {
        it.name.contains(query.trim(), ignoreCase = true)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.settings.page)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        ShelfHeaderTabBar(
            isNight = isNight,
            palette = palette,
            onTabChanged = onNightChange
        )
        if (!detailMode) {
            AppManagementSearchBar(query, onQueryChange, palette)
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(AppListSpacing.Normal)
        ) {
            if (detailMode) {
                val current = detail
                if (current != null) {
                    item(key = "shelf_header_detail") {
                        Column(modifier = Modifier.padding(horizontal = 12.dp)) {
                            DetailContent(
                                collection = current,
                                isSelected = current.id == selectedId,
                                palette = palette,
                                onSelect = { onSelect(current) },
                                onAddImages = onAddImages,
                                actions = itemActions(current),
                                onDeleteImage = onDeleteImage
                            )
                        }
                    }
                }
            } else {
                if (filtered.isEmpty() && query.isNotBlank()) {
                    item(key = "shelf_header_search_empty") {
                        AppManagementSearchEmptyHint(palette)
                    }
                }
                items(filtered, key = { it.id }) { collection ->
                    CollectionRow(
                        collection = collection,
                        selected = collection.id == selectedId,
                        palette = palette,
                        onClick = { onOpenDetail(collection) },
                        moreActions = itemActions(collection)
                    )
                }
            }
        }
        LegadoMiuixActionButton(
            text = stringResource(R.string.cover_collection_add),
            palette = palette.miuix,
            onClick = onCreate,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            cornerRadius = actionRadius
        )
    }
}

@Composable
private fun ShelfHeaderTabBar(
    isNight: Boolean,
    palette: AppManagementPalette,
    onTabChanged: (Boolean) -> Unit
) {
    AppManagementCard(
        palette = palette,
        modifier = Modifier.fillMaxWidth(),
        insidePadding = PaddingValues(4.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            HeaderTabButton(
                text = "日间主题",
                selected = !isNight,
                palette = palette,
                onClick = { onTabChanged(false) },
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(4.dp))
            HeaderTabButton(
                text = "夜间主题",
                selected = isNight,
                palette = palette,
                onClick = { onTabChanged(true) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HeaderTabButton(
    text: String,
    selected: Boolean,
    palette: AppManagementPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val actionRadius = palette.miuix.actionRadius ?: LocalContext.current.composeActionRadius()
    androidx.compose.material3.Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(actionRadius),
        color = if (selected) palette.settings.accent.copy(alpha = 0.14f) else Color.Transparent,
        contentColor = if (selected) palette.settings.accent else palette.settings.primaryText,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Text(
            text = text,
            color = if (selected) palette.settings.accent else palette.settings.primaryText,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun CollectionRow(
    collection: ShelfHeaderCollectionManager.Collection,
    selected: Boolean,
    palette: AppManagementPalette,
    onClick: () -> Unit,
    moreActions: List<AppManagementMenuAction>
) {
    AppManagementCard(
        palette = palette,
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        insidePadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeaderThumb(
                collection.images.firstOrNull(),
                modifier = Modifier.size(width = 84.dp, height = 56.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = collection.name,
                    color = palette.settings.primaryText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "${collection.images.size} 张图片" + if (selected) " · 当前使用" else "",
                    color = if (selected) palette.settings.accent else palette.settings.secondaryText,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            AppManagementMoreActionButton(
                actionsProvider = { moreActions },
                palette = palette,
                contentDescription = stringResource(R.string.more)
            )
        }
    }
}

@Composable
private fun DetailContent(
    collection: ShelfHeaderCollectionManager.Collection,
    isSelected: Boolean,
    palette: AppManagementPalette,
    onSelect: () -> Unit,
    onAddImages: () -> Unit,
    actions: List<AppManagementMenuAction>,
    onDeleteImage: (String) -> Unit
) {
    val actionRadius = LocalContext.current.composeActionRadius()
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedCollectionButton(
            text = "添加图片",
            palette = palette,
            onClick = onAddImages,
            cornerRadius = actionRadius,
            modifier = Modifier.weight(1f)
        )
        OutlinedCollectionButton(
            text = if (isSelected) "已设为当前" else "设为当前头图",
            palette = palette,
            onClick = onSelect,
            cornerRadius = actionRadius,
            modifier = Modifier.weight(1f)
        )
    }
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "点图片可删除，书架页点头图可切换本套下一张",
            color = palette.settings.secondaryText,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )
        AppManagementMoreActionButton(
            actionsProvider = { actions },
            palette = palette,
            contentDescription = stringResource(R.string.more)
        )
    }
    Spacer(Modifier.height(10.dp))
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.height(360.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(collection.images, key = { it }) { path ->
            Box(
                modifier = Modifier
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(palette.settings.rowPressed))
                    .clickable { onDeleteImage(path) }
            ) {
                HeaderThumb(path, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun OutlinedCollectionButton(
    text: String,
    palette: AppManagementPalette,
    onClick: () -> Unit,
    cornerRadius: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderColor = palette.settings.border?.let { Color(it) } ?: palette.settings.divider
    androidx.compose.material3.Surface(
        modifier = modifier
            .height(40.dp)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = Color(palette.settings.row),
        contentColor = palette.settings.accent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                color = palette.settings.accent,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HeaderThumb(path: String?, modifier: Modifier = Modifier) {
    val bitmap = rememberThumb(path)
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(RoundedCornerShape(8.dp))
        )
    } else {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF888888).copy(alpha = 0.2f))
        )
    }
}

@Composable
private fun rememberThumb(path: String?): androidx.compose.ui.graphics.ImageBitmap? {
    return androidx.compose.runtime.remember(path) {
        path?.let {
            runCatching {
                val options = BitmapFactory.Options().apply { inSampleSize = 4 }
                BitmapFactory.decodeFile(it, options)?.asImageBitmap()
            }.getOrNull()
        }
    }
}
