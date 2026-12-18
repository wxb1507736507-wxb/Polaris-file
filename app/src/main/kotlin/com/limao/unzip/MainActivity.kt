@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.limao.unzip

import android.content.ClipData
import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import androidx.lifecycle.lifecycleScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.limao.unzip.engine.api.CreateFormat
import com.limao.unzip.engine.error.ErrorCatalog
import com.limao.unzip.files.ArchiveScanner
import com.limao.unzip.files.ExtractHistory
import com.limao.unzip.files.FileItems
import com.limao.unzip.files.FileListActivity
import com.limao.unzip.files.FileOpener
import com.limao.unzip.files.GifConvertActivity
import com.limao.unzip.files.StorageAnalysisActivity
import com.limao.unzip.ui.PolarisActionSheet
import com.limao.unzip.ui.PolarisConfirmDialog
import com.limao.unzip.ui.PolarisConnectedButtonGroup
import com.limao.unzip.ui.PolarisEmptyState
import com.limao.unzip.ui.PolarisFileThumb
import com.limao.unzip.ui.PolarisFolderPickerSheet
import com.limao.unzip.ui.PolarisInputDialog
import com.limao.unzip.ui.PolarisM3ETheme
import com.limao.unzip.ui.PolarisSectionHeader
import com.limao.unzip.ui.SheetAction
import com.limao.unzip.webdav.WebDavActivity
import com.limao.unzip.worker.CompressWorker
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private data class RecentItem(
        val name: String,
        val path: String?,
        val uri: Uri?,
        val size: Long,
        val time: Long,
        val isExtractedDir: Boolean,
    )

    private data class StorageSnapshot(
        val totalBytes: Long,
        val availBytes: Long,
        val usedBytes: Long,
        val percent: Int,
    )

    private data class CategoryEntry(
        val key: String,
        val label: String,
        val icon: ImageVector,
        val shape: Shape,
        val containerColor: Color,
        val contentColor: Color,
    )

    private var hasPermission by mutableStateOf(false)
    private var selectedTab by mutableIntStateOf(lastTab)
    private var storageSnapshot by mutableStateOf(readStorage())
    private var categoryCounts by mutableStateOf<Map<String, Int>>(emptyMap())
    private var recentItems by mutableStateOf<List<RecentItem>>(emptyList())
    private var recentJob: Job? = null
    private var countsJob: Job? = null
    private val storagePermissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasPermission = hasStorageAccess()
        if (hasPermission) refreshData()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ObjectGraph.init(this)
        hasPermission = hasStorageAccess()
        selectedTab = savedInstanceState?.getInt("selected_tab", lastTab) ?: lastTab

        setContent {
            PolarisM3ETheme {
                if (!hasPermission) {
                    PermissionGuideScreen(
                        onGrant = ::requestAllFilesPermission,
                    )
                } else {
                    MainHomeScreen()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val granted = hasStorageAccess()
        hasPermission = granted
        if (granted) {
            refreshData()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("selected_tab", selectedTab)
        super.onSaveInstanceState(outState)
    }

    companion object {
        @Volatile
        var lastTab = 0
    }

    private fun readStorage(): StorageSnapshot {
        return runCatching {
            val stat = StatFs(Environment.getExternalStorageDirectory().absolutePath)
            val total = stat.totalBytes
            val avail = stat.availableBytes
            val used = (total - avail).coerceAtLeast(0L)
            val pct = if (total > 0L) ((used * 100L) / total).toInt().coerceIn(0, 100) else 0
            StorageSnapshot(total, avail, used, pct)
        }.getOrElse {
            StorageSnapshot(0L, 0L, 0L, 0)
        }
    }

    private fun refreshData() {
        storageSnapshot = readStorage()
        refreshCategoryCounts()
        refreshRecent()
    }

    private fun requestAllFilesPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            storagePermissionRequest.launch(
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE),
            )
            return
        }
        runCatching {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:$packageName"),
                ),
            )
        }
    }

    private fun hasStorageAccess(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else {
        listOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE).all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    @Composable
    private fun PermissionGuideScreen(onGrant: () -> Unit) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(MaterialShapes.Sunny.toShape())
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(44.dp),
                    )
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.guide_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(28.dp))
                Button(
                    onClick = onGrant,
                    contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.guide_grant),
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                }
            }
        }
    }

    @Composable
    private fun MainHomeScreen() {
        var actionSheetItem by remember { mutableStateOf<RecentItem?>(null) }
        var renameItem by remember { mutableStateOf<RecentItem?>(null) }
        var deleteItem by remember { mutableStateOf<RecentItem?>(null) }
        var showFolderPicker by remember { mutableStateOf(false) }
        var compressFormatDir by remember { mutableStateOf<File?>(null) }
        val tabStateHolder = rememberSaveableStateHolder()

        Scaffold(
            containerColor = MaterialTheme.colorScheme.surface,
            bottomBar = {
                ShortNavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    ShortNavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = {
                            selectedTab = 0
                            lastTab = 0
                        },
                        icon = {
                            Icon(
                                imageVector = if (selectedTab == 0) Icons.Rounded.Folder else Icons.Outlined.Folder,
                                contentDescription = stringResource(R.string.tab_files),
                            )
                        },
                        label = { Text(stringResource(R.string.tab_files)) },
                    )
                    ShortNavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = {
                            selectedTab = 1
                            lastTab = 1
                        },
                        icon = {
                            Icon(
                                imageVector = if (selectedTab == 1) Icons.Rounded.Build else Icons.Outlined.Build,
                                contentDescription = stringResource(R.string.tab_tools),
                            )
                        },
                        label = { Text(stringResource(R.string.tab_tools)) },
                    )
                    ShortNavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = {
                            selectedTab = 2
                            lastTab = 2
                        },
                        icon = {
                            Icon(
                                imageVector = if (selectedTab == 2) Icons.Rounded.Settings else Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.tab_mine),
                            )
                        },
                        label = { Text(stringResource(R.string.tab_mine)) },
                    )
                }
            },
        ) { innerPadding ->
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "main_tab",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding()),
            ) { tab ->
                tabStateHolder.SaveableStateProvider(tab) {
                    when (tab) {
                        0 -> FilesTabContent(
                            onOpenAllFiles = { onCategory("browser") },
                            onCategoryClick = ::onCategory,
                            onRecentClick = ::openRecent,
                            onRecentLongClick = { actionSheetItem = it },
                        )
                        1 -> ToolsTabContent(
                            onBrowseArchives = { onCategory("archives") },
                            onCompressFolder = { showFolderPicker = true },
                            onCompressSelection = { onCategory("browser") },
                            onOpenGifTool = { GifConvertActivity.launch(this@MainActivity) },
                        )
                        else -> SettingsTabContent()
                    }
                }
            }
        }

        actionSheetItem?.let { item ->
            val actions = buildList {
                add(
                    SheetAction(
                        label = stringResource(R.string.ops_open),
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        onClick = { openRecent(item) },
                    ),
                )
                if (item.path != null) {
                    add(
                        SheetAction(
                            label = stringResource(R.string.ops_rename),
                            icon = Icons.Rounded.DriveFileRenameOutline,
                            onClick = { renameItem = item },
                        ),
                    )
                    add(
                        SheetAction(
                            label = stringResource(R.string.ops_copy_path),
                            icon = Icons.Rounded.ContentCopy,
                            onClick = { copyPath(item.path) },
                        ),
                    )
                    add(
                        SheetAction(
                            label = stringResource(R.string.ops_delete),
                            icon = Icons.Rounded.Delete,
                            destructive = true,
                            onClick = { deleteItem = item },
                        ),
                    )
                }
            }
            PolarisActionSheet(
                title = item.name,
                subtitle = item.path,
                actions = actions,
                onDismiss = { actionSheetItem = null },
            )
        }

        renameItem?.let { item ->
            val path = item.path
            if (path != null) {
                val src = File(path)
                PolarisInputDialog(
                    title = stringResource(R.string.ops_rename),
                    initialValue = src.name,
                    placeholder = stringResource(R.string.input_name),
                    onConfirm = { newName ->
                        renameItem = null
                        val target = src.parentFile?.let { File(it, newName) }
                        if (newName.isNotEmpty() && target != null && !target.exists() && src.renameTo(target)) {
                            if (item.isExtractedDir) {
                                ExtractHistory.updateDst(this, src.absolutePath, target.absolutePath)
                            }
                            toast(getString(R.string.renamed_ok))
                            refreshRecent()
                        } else {
                            toast(getString(R.string.name_exists))
                        }
                    },
                    onDismiss = { renameItem = null },
                )
            }
        }

        deleteItem?.let { item ->
            val path = item.path
            if (path != null) {
                PolarisConfirmDialog(
                    title = stringResource(R.string.ops_delete),
                    message = stringResource(R.string.delete_confirm, item.name),
                    confirmLabel = stringResource(R.string.ops_delete),
                    destructive = true,
                    onConfirm = {
                        deleteItem = null
                        Thread {
                            val file = File(path)
                            val ok = if (file.isDirectory) file.deleteRecursively() else file.delete()
                            runOnUiThread {
                                toast(getString(if (ok) R.string.deleted_ok else R.string.op_failed))
                                if (ok) refreshData()
                            }
                        }.start()
                    },
                    onDismiss = { deleteItem = null },
                )
            }
        }

        if (showFolderPicker) {
            PolarisFolderPickerSheet(
                title = stringResource(R.string.tools_pick_folder),
                confirmLabel = stringResource(R.string.tools_pick_this),
                onPick = { dir -> compressFormatDir = dir },
                onDismiss = { showFolderPicker = false },
            )
        }

        compressFormatDir?.let { dir ->
            PolarisActionSheet(
                title = stringResource(R.string.tools_pick_format, dir.name),
                subtitle = dir.absolutePath,
                actions = listOf(
                    SheetAction(
                        label = "ZIP (.zip)",
                        icon = Icons.Rounded.FolderZip,
                        onClick = { enqueueFolderCompress(dir, CreateFormat.ZIP) },
                    ),
                    SheetAction(
                        label = "7Z (.7z)",
                        icon = Icons.Rounded.Archive,
                        onClick = { enqueueFolderCompress(dir, CreateFormat.SEVEN_Z) },
                    ),
                    SheetAction(
                        label = "TAR.GZ (.tar.gz)",
                        icon = Icons.Rounded.FolderZip,
                        onClick = { enqueueFolderCompress(dir, CreateFormat.TAR_GZ) },
                    ),
                ),
                onDismiss = { compressFormatDir = null },
            )
        }
    }

    @Composable
    private fun FilesTabContent(
        onOpenAllFiles: () -> Unit,
        onCategoryClick: (String) -> Unit,
        onRecentClick: (RecentItem) -> Unit,
        onRecentLongClick: (RecentItem) -> Unit,
    ) {
        val scheme = MaterialTheme.colorScheme
        val categories = listOf(
            CategoryEntry("archives", stringResource(R.string.cat_archives), Icons.Rounded.FolderZip, MaterialShapes.Square.toShape(), scheme.primaryContainer, scheme.onPrimaryContainer),
            CategoryEntry("download", stringResource(R.string.cat_download), Icons.Rounded.Download, MaterialShapes.Cookie4Sided.toShape(), scheme.secondaryContainer, scheme.onSecondaryContainer),
            CategoryEntry("images", stringResource(R.string.cat_images), Icons.Rounded.Image, MaterialShapes.Clover4Leaf.toShape(), scheme.tertiaryContainer, scheme.onTertiaryContainer),
            CategoryEntry("video", stringResource(R.string.cat_video), Icons.Rounded.VideoFile, MaterialShapes.SoftBurst.toShape(), scheme.primaryContainer, scheme.onPrimaryContainer),
            CategoryEntry("audio", stringResource(R.string.cat_audio), Icons.Rounded.AudioFile, MaterialShapes.Sunny.toShape(), scheme.secondaryContainer, scheme.onSecondaryContainer),
            CategoryEntry("docs", stringResource(R.string.cat_docs), Icons.Rounded.Description, MaterialShapes.Square.toShape(), scheme.tertiaryContainer, scheme.onTertiaryContainer),
            CategoryEntry("apk", stringResource(R.string.cat_apk), Icons.Rounded.Android, MaterialShapes.Gem.toShape(), scheme.primaryContainer, scheme.onPrimaryContainer),
            CategoryEntry("browser", stringResource(R.string.cat_all), Icons.Rounded.FolderOpen, MaterialShapes.Circle.toShape(), scheme.secondaryContainer, scheme.onSecondaryContainer),
            CategoryEntry("storage", stringResource(R.string.cat_analysis), Icons.Rounded.Memory, MaterialShapes.Cookie6Sided.toShape(), scheme.tertiaryContainer, scheme.onTertiaryContainer),
            CategoryEntry("recent", stringResource(R.string.cat_recent), Icons.Rounded.History, MaterialShapes.Square.toShape(), scheme.primaryContainer, scheme.onPrimaryContainer),
            CategoryEntry("webdav", stringResource(R.string.cat_webdav), Icons.Rounded.Cloud, MaterialShapes.Puffy.toShape(), scheme.secondaryContainer, scheme.onSecondaryContainer),
        )

        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    FilledTonalButton(
                        onClick = onOpenAllFiles,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.padding(end = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.cat_all),
                            style = MaterialTheme.typography.labelLargeEmphasized,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(key = "storage_hero") {
                    StorageHeroCard(
                        snapshot = storageSnapshot,
                        onClick = { onCategoryClick("storage") },
                    )
                }

                item(key = "category_grid") {
                    CategoryGridCard(
                        categories = categories,
                        counts = categoryCounts,
                        onCategoryClick = onCategoryClick,
                    )
                }

                item(key = "recent_header") {
                    PolarisSectionHeader(
                        title = stringResource(R.string.recent_files),
                        trailing = {
                            if (recentItems.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.count_items, recentItems.size),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                    )
                }

                if (recentItems.isEmpty()) {
                    item(key = "recent_empty") {
                        PolarisEmptyState(
                            icon = Icons.Rounded.History,
                            title = stringResource(R.string.list_none),
                        )
                    }
                } else {
                    item(key = "recent_list") {
                        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                            recentItems.forEachIndexed { index, item ->
                                SegmentedListItem(
                                    onClick = { onRecentClick(item) },
                                    onLongClick = { onRecentLongClick(item) },
                                    shapes = ListItemDefaults.segmentedShapes(index = index, count = recentItems.size),
                                    colors = ListItemDefaults.segmentedColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    ),
                                    leadingContent = {
                                        PolarisFileThumb(
                                            name = item.name,
                                            path = item.path,
                                            isDir = item.isExtractedDir,
                                        )
                                    },
                                    supportingContent = {
                                        val subtitle = when {
                                            item.isExtractedDir -> stringResource(R.string.extracted_badge).substringBefore(" ·")
                                            item.size > 0 -> ErrorCatalog.formatBytes(item.size)
                                            else -> ""
                                        }
                                        if (subtitle.isNotEmpty()) {
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    },
                                    content = {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.MiddleEllipsis,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun StorageHeroCard(
        snapshot: StorageSnapshot,
        onClick: () -> Unit,
    ) {
        Card(
            onClick = onClick,
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.storage_title),
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(
                                R.string.used_of,
                                ErrorCatalog.formatBytes(snapshot.usedBytes),
                                ErrorCatalog.formatBytes(snapshot.totalBytes),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                        )
                    }
                    Text(
                        text = "${snapshot.percent}%",
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.height(14.dp))
                LinearWavyProgressIndicator(
                    progress = { (snapshot.percent / 100f).coerceIn(0f, 1f) },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    @Composable
    private fun CategoryGridCard(
        categories: List<CategoryEntry>,
        counts: Map<String, Int>,
        onCategoryClick: (String) -> Unit,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                categories.chunked(4).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        rowItems.forEach { cat ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 108.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onCategoryClick(cat.key) }
                                    .padding(vertical = 6.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(cat.shape)
                                        .background(cat.containerColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = cat.icon,
                                        contentDescription = cat.label,
                                        tint = cat.contentColor,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = cat.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                                val count = counts[cat.key]
                                if (count != null) {
                                    Text(
                                        text = count.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        repeat(4 - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun ToolsTabContent(
        onBrowseArchives: () -> Unit,
        onCompressFolder: () -> Unit,
        onCompressSelection: () -> Unit,
        onOpenGifTool: () -> Unit,
    ) {
        val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
        val scheme = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
        ) {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.tab_tools),
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                    )
                },
                subtitle = {
                    Text(
                        text = stringResource(R.string.tools_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "extract_section") {
                    PolarisSectionHeader(title = stringResource(R.string.tools_section_extract))
                }
                item(key = "extract_list") {
                    SegmentedListItem(
                        onClick = onBrowseArchives,
                        shapes = ListItemDefaults.shapes(shape = MaterialTheme.shapes.extraLarge),
                        colors = ListItemDefaults.segmentedColors(
                            containerColor = scheme.surfaceContainerLow,
                        ),
                        leadingContent = {
                            ToolBadge(
                                icon = Icons.Rounded.FolderZip,
                                shape = MaterialShapes.Cookie4Sided.toShape(),
                                containerColor = scheme.tertiaryContainer,
                                contentColor = scheme.onTertiaryContainer,
                            )
                        },
                        supportingContent = {
                            Text(stringResource(R.string.tools_browse_archives_desc))
                        },
                        trailingContent = {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                        },
                        content = {
                            Text(
                                text = stringResource(R.string.tools_browse_archives),
                                style = MaterialTheme.typography.titleMediumEmphasized,
                            )
                        },
                    )
                }

                item(key = "compress_section") {
                    PolarisSectionHeader(title = stringResource(R.string.tools_section_compress))
                }
                item(key = "compress_list") {
                    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                        SegmentedListItem(
                            onClick = onCompressFolder,
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                            colors = ListItemDefaults.segmentedColors(
                                containerColor = scheme.surfaceContainerLow,
                            ),
                            leadingContent = {
                                ToolBadge(
                                    icon = Icons.Rounded.CreateNewFolder,
                                    shape = MaterialShapes.Square.toShape(),
                                    containerColor = scheme.primaryContainer,
                                    contentColor = scheme.onPrimaryContainer,
                                )
                            },
                            supportingContent = {
                                Text(stringResource(R.string.tools_compress_folder_desc))
                            },
                            trailingContent = {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                            },
                            content = {
                                Text(
                                    text = stringResource(R.string.tools_compress_folder),
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                )
                            },
                        )
                        SegmentedListItem(
                            onClick = onCompressSelection,
                            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                            colors = ListItemDefaults.segmentedColors(
                                containerColor = scheme.surfaceContainerLow,
                            ),
                            leadingContent = {
                                ToolBadge(
                                    icon = Icons.Rounded.SelectAll,
                                    shape = MaterialShapes.SoftBurst.toShape(),
                                    containerColor = scheme.secondaryContainer,
                                    contentColor = scheme.onSecondaryContainer,
                                )
                            },
                            supportingContent = {
                                Text(stringResource(R.string.tools_compress_multi_desc))
                            },
                            trailingContent = {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                            },
                            content = {
                                Text(
                                    text = stringResource(R.string.tools_compress_multi),
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                )
                            },
                        )
                    }
                }

                item(key = "gif_section") {
                    PolarisSectionHeader(title = stringResource(R.string.gif_tool_title))
                }
                item(key = "gif_list") {
                    SegmentedListItem(
                        onClick = onOpenGifTool,
                        shapes = ListItemDefaults.shapes(shape = MaterialTheme.shapes.extraLarge),
                        colors = ListItemDefaults.segmentedColors(
                            containerColor = scheme.surfaceContainerLow,
                        ),
                        leadingContent = {
                            ToolBadge(
                                icon = Icons.Rounded.GifBox,
                                shape = MaterialShapes.Clover4Leaf.toShape(),
                                containerColor = scheme.tertiaryContainer,
                                contentColor = scheme.onTertiaryContainer,
                            )
                        },
                        supportingContent = {
                            Text(stringResource(R.string.gif_tool_desc))
                        },
                        trailingContent = {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                        },
                        content = {
                            Text(
                                text = stringResource(R.string.gif_tool_title),
                                style = MaterialTheme.typography.titleMediumEmphasized,
                            )
                        },
                    )
                }
            }
        }
    }

    @Composable
    private fun ToolBadge(
        icon: ImageVector,
        shape: Shape,
        containerColor: Color,
        contentColor: Color,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(shape)
                .background(containerColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(22.dp),
            )
        }
    }

    @Composable
    private fun SettingsTabContent() {
        val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
        val scheme = MaterialTheme.colorScheme
        val savedMode = remember { ThemeStore.saved(this) }
        var selectedThemeMode by remember { mutableStateOf(savedMode) }
        val langTags = listOf("中文" to "zh-CN", "English" to "en")
        val currentTag = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        val effectiveLanguage = resources.configuration.locales[0].language
        var selectedLang by remember(currentTag, effectiveLanguage) {
            mutableStateOf(if (effectiveLanguage == "en") "en" else "zh-CN")
        }
        val versionName = remember {
            runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "?"
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
        ) {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.tab_mine),
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                    )
                },
                subtitle = {
                    Text(
                        text = stringResource(R.string.mine_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = scheme.surface,
                    scrolledContainerColor = scheme.surfaceContainer,
                ),
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "settings_storage_header") {
                    PolarisSectionHeader(title = stringResource(R.string.settings_section_storage))
                }
                item(key = "settings_storage_card") {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = scheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.storage_title),
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = scheme.onSurface,
                                )
                                Text(
                                    text = "${storageSnapshot.percent}%",
                                    style = MaterialTheme.typography.titleLargeEmphasized,
                                    color = scheme.primary,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            LinearWavyProgressIndicator(
                                progress = { (storageSnapshot.percent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = stringResource(
                                    R.string.used_of,
                                    ErrorCatalog.formatBytes(storageSnapshot.usedBytes),
                                    ErrorCatalog.formatBytes(storageSnapshot.totalBytes),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Storage,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(
                                        R.string.mine_free,
                                        ErrorCatalog.formatBytes(storageSnapshot.availBytes),
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurface,
                                )
                            }
                        }
                    }
                }

                item(key = "settings_general_header") {
                    PolarisSectionHeader(title = stringResource(R.string.settings_section_general))
                }
                item(key = "settings_general_card") {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = scheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.mine_theme),
                                style = MaterialTheme.typography.titleSmallEmphasized,
                                color = scheme.onSurface,
                            )
                            Spacer(Modifier.height(10.dp))
                            PolarisConnectedButtonGroup(
                                options = listOf(
                                    stringResource(R.string.theme_light) to ThemeStore.MODE_LIGHT,
                                    stringResource(R.string.theme_dark) to ThemeStore.MODE_DARK,
                                    stringResource(R.string.theme_system) to ThemeStore.MODE_SYSTEM,
                                ),
                                selectedValue = selectedThemeMode,
                                onSelect = { mode ->
                                    selectedThemeMode = mode
                                    ThemeStore.set(applicationContext, mode)
                                },
                                icons = listOf(
                                    Icons.Rounded.LightMode,
                                    Icons.Rounded.DarkMode,
                                    Icons.Rounded.SettingsBrightness,
                                ),
                            )
                            Spacer(Modifier.height(18.dp))
                            Text(
                                text = stringResource(R.string.mine_lang),
                                style = MaterialTheme.typography.titleSmallEmphasized,
                                color = scheme.onSurface,
                            )
                            Spacer(Modifier.height(10.dp))
                            PolarisConnectedButtonGroup(
                                options = langTags,
                                selectedValue = selectedLang,
                                onSelect = { tag ->
                                    selectedLang = tag
                                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
                                },
                            )
                        }
                    }
                }

                item(key = "settings_about_header") {
                    PolarisSectionHeader(title = stringResource(R.string.settings_section_about))
                }
                item(key = "settings_about_list") {
                    val granted = hasPermission
                    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                        SegmentedListItem(
                            onClick = {},
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
                            colors = ListItemDefaults.segmentedColors(containerColor = scheme.surfaceContainerLow),
                            leadingContent = {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                )
                            },
                            trailingContent = {
                                Text(
                                    text = versionName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurfaceVariant,
                                )
                            },
                            content = {
                                Text(
                                    text = stringResource(R.string.settings_version),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            },
                        )
                        SegmentedListItem(
                            onClick = { if (!granted) requestAllFilesPermission() },
                            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
                            colors = ListItemDefaults.segmentedColors(containerColor = scheme.surfaceContainerLow),
                            leadingContent = {
                                Icon(
                                    imageVector = if (granted) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                )
                            },
                            trailingContent = {
                                Text(
                                    text = stringResource(if (granted) R.string.mine_perm_granted else R.string.mine_perm_denied),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurfaceVariant,
                                )
                            },
                            content = {
                                Text(
                                    text = stringResource(R.string.settings_permission),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            },
                        )
                        SegmentedListItem(
                            onClick = {},
                            shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
                            colors = ListItemDefaults.segmentedColors(containerColor = scheme.surfaceContainerLow),
                            leadingContent = {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                )
                            },
                            trailingContent = {
                                Text(
                                    text = stringResource(R.string.settings_privacy_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurfaceVariant,
                                )
                            },
                            content = {
                                Text(
                                    text = stringResource(R.string.settings_privacy),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    private fun openRecent(item: RecentItem) {
        FileOpener.open(this, item.name, item.path, item.uri, isDirHint = item.isExtractedDir)
    }

    private fun copyPath(path: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("path", path))
        toast(getString(R.string.copied))
    }

    private fun enqueueFolderCompress(dir: File, format: CreateFormat) {
        val out = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "${dir.name}.${format.extension}",
        )
        val request = OneTimeWorkRequestBuilder<CompressWorker>()
            .setInputData(
                workDataOf(
                    CompressWorker.KEY_SRC_PATH to dir.absolutePath,
                    CompressWorker.KEY_OUT_PATH to out.absolutePath,
                    CompressWorker.KEY_FORMAT to format.name,
                ),
            )
            .build()
        ObjectGraph.resetJobState()
        WorkManager.getInstance(this).enqueue(request)
        toast(getString(R.string.toast_compressing, out.name))
    }

    private fun refreshCategoryCounts() {
        if (countsJob?.isActive == true) return
        countsJob = lifecycleScope.launch {
            categoryCounts = withContext(Dispatchers.IO) {
                val counts = HashMap<String, Int>()
                runCatching { counts["archives"] = ArchiveScanner.scanRoots(this@MainActivity).size }
                runCatching {
                    counts["download"] = Environment
                        .getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                        .listFiles()?.count { it.isFile } ?: 0
                }
                runCatching { counts.putAll(FileItems.counts(this@MainActivity)) }
                counts
            }
        }
    }

    private fun onCategory(key: String) {
        when (key) {
            "storage" -> startActivity(Intent(this, StorageAnalysisActivity::class.java))
            "webdav" -> startActivity(Intent(this, WebDavActivity::class.java))
            "recent" -> startActivity(Intent(this, FileListActivity::class.java).apply {
                putExtra(FileListActivity.EXTRA_MODE, "recent")
            })
            else -> startActivity(
                Intent(this, FileListActivity::class.java).apply {
                    putExtra(FileListActivity.EXTRA_MODE, key)
                    if (key == "browser") {
                        putExtra(FileListActivity.EXTRA_PATH, Environment.getExternalStorageDirectory().absolutePath)
                    }
                },
            )
        }
    }

    private fun refreshRecent() {
        recentJob?.cancel()
        recentJob = lifecycleScope.launch {
            recentItems = withContext(Dispatchers.IO) {
                FileItems.recentMixed(this@MainActivity).map { e ->
                    RecentItem(e.name, e.path, e.uri, e.size, e.time, e.isDir)
                }
            }
        }
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
