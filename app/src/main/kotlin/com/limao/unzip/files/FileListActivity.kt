@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalFoundationApi::class,
)

package com.limao.unzip.files

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.limao.unzip.ObjectGraph
import com.limao.unzip.R
import com.limao.unzip.engine.api.CompressRequest
import com.limao.unzip.engine.api.CreateFormat
import com.limao.unzip.engine.api.ExtractResult
import com.limao.unzip.engine.error.ErrorCatalog
import com.limao.unzip.io.AndroidFileArchiveOutput
import com.limao.unzip.ui.PolarisActionSheet
import com.limao.unzip.ui.PolarisConfirmDialog
import com.limao.unzip.ui.PolarisEmptyState
import com.limao.unzip.ui.PolarisFileThumb
import com.limao.unzip.ui.PolarisFolderPickerSheet
import com.limao.unzip.ui.PolarisInputDialog
import com.limao.unzip.ui.PolarisLoadingState
import com.limao.unzip.ui.PolarisM3ETheme
import com.limao.unzip.ui.SheetAction
import com.limao.unzip.worker.CompressWorker
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FileListActivity : AppCompatActivity() {

    private var mode: String = "archives"
    private var browserPath: String? = null
    private var titleText: String = ""
    private val dfmt = SimpleDateFormat("yyyy/M/d", Locale.getDefault())

    private var dualMode by mutableStateOf(false)
    private var isLoading by mutableStateOf(true)
    private var items by mutableStateOf<List<Entry>>(emptyList())
    private var docFilter by mutableIntStateOf(0)
    private var searchQuery by mutableStateOf("")
    private var searchVisible by mutableStateOf(false)
    private val selection = mutableStateMapOf<String, Entry>()
    private var reloadJob: Job? = null
    private var restoredSelection: Set<String> = emptySet()
    private var loadError by mutableStateOf(false)

    private data class RenameExtConfirm(
        val entry: Entry,
        val newName: String,
        val oldExt: String,
        val newExt: String,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        dualMode = getSharedPreferences("ui", MODE_PRIVATE).getBoolean("dual", false)
        mode = intent.getStringExtra(EXTRA_MODE) ?: "archives"
        browserPath = intent.getStringExtra(EXTRA_PATH) ?: Environment.getExternalStorageDirectory().absolutePath
        searchQuery = savedInstanceState?.getString("search_query").orEmpty()
        searchVisible = savedInstanceState?.getBoolean("search_visible") ?: false
        docFilter = savedInstanceState?.getInt("doc_filter") ?: 0
        restoredSelection = savedInstanceState?.getStringArrayList("selection")?.toSet() ?: emptySet()
        ObjectGraph.init(this)
        titleText = when (mode) {
            "archives" -> getString(R.string.cat_archives)
            "download" -> getString(R.string.cat_download)
            "images" -> getString(R.string.cat_images)
            "video" -> getString(R.string.cat_video)
            "audio" -> getString(R.string.cat_audio)
            "docs" -> getString(R.string.cat_docs)
            "apk" -> getString(R.string.cat_apk)
            "recent" -> getString(R.string.cat_recent)
            "browser" -> File(browserPath ?: Environment.getExternalStorageDirectory().absolutePath).name.ifEmpty { getString(R.string.cat_all) }
            else -> getString(R.string.cat_all)
        }

        setContent {
            PolarisM3ETheme {
                FileListScreen()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("search_query", searchQuery)
        outState.putBoolean("search_visible", searchVisible)
        outState.putInt("doc_filter", docFilter)
        outState.putStringArrayList("selection", ArrayList(selection.keys + restoredSelection))
        super.onSaveInstanceState(outState)
    }

    @Composable
    private fun FileListScreen() {
        val shown by remember(items, docFilter, searchQuery) {
            derivedStateOf {
                items.filter { e ->
                    !FileItems.isInternalTemp(e.name) &&
                        (mode != "docs" || docFilter == 0 || FileItems.docGroup(e.name) == docFilter - 1) &&
                        (searchQuery.isEmpty() || e.name.contains(searchQuery, ignoreCase = true))
                }
            }
        }
        val inSelect = selection.isNotEmpty()

        var opsEntry by remember { mutableStateOf<Entry?>(null) }
        var detailsEntry by remember { mutableStateOf<Entry?>(null) }
        var renameEntryState by remember { mutableStateOf<Entry?>(null) }
        var renameExtConfirm by remember { mutableStateOf<RenameExtConfirm?>(null) }
        var deleteSingleEntry by remember { mutableStateOf<Entry?>(null) }
        var confirmDeleteMulti by remember { mutableStateOf(false) }
        var showNewSheet by remember { mutableStateOf(false) }
        var newItemIsDir by remember { mutableStateOf<Boolean?>(null) }
        var copyMoveTarget by remember { mutableStateOf<Boolean?>(null) }

        BackHandler(enabled = inSelect || searchVisible) {
            if (inSelect) {
                selection.clear()
            } else if (searchVisible) {
                searchVisible = false
                searchQuery = ""
            }
        }

        val countSubtitle = when {
            inSelect -> stringResource(R.string.sel_title, selection.size)
            searchQuery.isNotEmpty() -> stringResource(R.string.search_badge, shown.size, searchQuery)
            else -> stringResource(R.string.count_items, shown.size)
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                Column {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    if (inSelect) selection.clear() else finish()
                                },
                            ) {
                                Icon(
                                    imageVector = if (inSelect) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(if (inSelect) R.string.sel_exit else R.string.navigate_back),
                                )
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = if (inSelect) stringResource(R.string.sel_title, selection.size) else titleText,
                                    style = MaterialTheme.typography.titleLargeEmphasized,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = countSubtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        },
                        actions = {
                            if (inSelect) {
                                IconButton(onClick = { selectAll(shown) }) {
                                    Icon(Icons.Rounded.SelectAll, contentDescription = stringResource(R.string.sel_all))
                                }
                            } else {
                                IconButton(onClick = ::toggleLayout) {
                                    Icon(
                                        imageVector = if (dualMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                                        contentDescription = stringResource(if (dualMode) R.string.view_list else R.string.view_grid),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        searchVisible = !searchVisible
                                        if (!searchVisible) searchQuery = ""
                                    },
                                ) {
                                    Icon(
                                        imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                                        contentDescription = stringResource(R.string.search_hint),
                                    )
                                }
                                if (mode == "browser") {
                                    IconButton(onClick = { showNewSheet = true }) {
                                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.new_folder))
                                    }
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = if (inSelect) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    )

                    AnimatedVisibility(visible = searchVisible && !inSelect) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                placeholder = { Text(stringResource(R.string.search_hint)) },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Rounded.Close, contentDescription = null)
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }

                    if (mode == "docs") {
                        val docLabels = listOf(
                            stringResource(R.string.filter_all), "PDF", "Word",
                            stringResource(R.string.filter_spreadsheets), stringResource(R.string.filter_slides),
                            stringResource(R.string.filter_text), stringResource(R.string.filter_other),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            itemsIndexed(docLabels) { idx, label ->
                                FilterChip(
                                    selected = docFilter == idx,
                                    onClick = { docFilter = idx },
                                    label = { Text(label) },
                                    leadingIcon = if (docFilter == idx) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                )
                            }
                        }
                    }
                }
            },
            bottomBar = {
                when {
                    inSelect -> SelectionBottomBar(
                        selectedCount = selection.size,
                        onSelectAll = { selectAll(shown) },
                        onCopy = { copyMoveTarget = false },
                        onMove = { copyMoveTarget = true },
                        onDelete = { confirmDeleteMulti = true },
                        onRename = { selection.values.firstOrNull()?.let { renameEntryState = it } },
                        onCompress = ::opCompressSelected,
                        onShare = ::opShareSelected,
                        onExit = { selection.clear() },
                    )
                    mode == "browser" && browserPath != null -> BrowserCompressBar(
                        onCompress = { fmt -> startCompress(File(browserPath!!), fmt) },
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                when {
                    isLoading -> PolarisLoadingState(modifier = Modifier.align(Alignment.Center))
                    loadError -> PolarisEmptyState(
                        icon = Icons.Rounded.FolderOff,
                        title = stringResource(R.string.op_failed),
                        modifier = Modifier.align(Alignment.Center),
                        action = { FilledTonalButton(onClick = ::reload) { Text(stringResource(R.string.retry)) } },
                    )
                    shown.isEmpty() -> PolarisEmptyState(
                        icon = Icons.Rounded.FolderOff,
                        title = stringResource(R.string.list_none),
                        modifier = Modifier.align(Alignment.Center),
                    )
                    dualMode -> LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(shown, key = { it.path ?: "${it.uri}_${it.name}_${it.time}" }) { entry ->
                            val isSelected = entry.path != null && selection.containsKey(entry.path)
                            FileGridCard(
                                entry = entry,
                                selected = isSelected,
                                onClick = {
                                    if (inSelect && entry.path != null) toggleSelect(entry) else onEntry(entry)
                                },
                                onLongClick = {
                                    if (entry.path != null) toggleSelect(entry) else opsEntry = entry
                                },
                                onMoreClick = { opsEntry = entry },
                            )
                        }
                    }
                    else -> LazyColumn(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(shown, key = { _, it -> it.path ?: "${it.uri}_${it.name}_${it.time}" }) { index, entry ->
                            val isSelected = entry.path != null && selection.containsKey(entry.path)
                            SegmentedListItem(
                                onClick = {
                                    if (inSelect && entry.path != null) toggleSelect(entry) else onEntry(entry)
                                },
                                onLongClick = {
                                    if (entry.path != null) toggleSelect(entry) else opsEntry = entry
                                },
                                shapes = ListItemDefaults.segmentedShapes(index = index, count = shown.size),
                                colors = ListItemDefaults.segmentedColors(
                                    containerColor = if (isSelected) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                ),
                                leadingContent = {
                                    PolarisFileThumb(
                                        name = entry.name,
                                        path = entry.path,
                                        isDir = entry.isDir,
                                        thumbKey = entry.thumbKey,
                                        selected = isSelected,
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text = subOf(entry),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                trailingContent = {
                                    if (!inSelect) {
                                        IconButton(onClick = { opsEntry = entry }) {
                                            Icon(
                                                imageVector = Icons.Rounded.MoreVert,
                                                contentDescription = stringResource(R.string.more_actions),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                },
                                content = {
                                    Text(
                                        text = entry.name,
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

        opsEntry?.let { entry ->
            val actions = buildList {
                if (entry.path != null) {
                    if (isTextName(entry.name)) {
                        add(
                            SheetAction(
                                label = stringResource(R.string.ops_edit),
                                icon = Icons.Rounded.Edit,
                                onClick = { openEditor(File(entry.path)) },
                            ),
                        )
                    }
                    add(
                        SheetAction(
                            label = stringResource(R.string.ops_rename),
                            icon = Icons.Rounded.DriveFileRenameOutline,
                            onClick = { renameEntryState = entry },
                        ),
                    )
                    add(
                        SheetAction(
                            label = stringResource(R.string.ops_copy_path),
                            icon = Icons.Rounded.ContentCopy,
                            onClick = { copyPath(entry.path) },
                        ),
                    )
                    add(
                        SheetAction(
                            label = stringResource(R.string.ops_delete),
                            icon = Icons.Rounded.Delete,
                            destructive = true,
                            onClick = { deleteSingleEntry = entry },
                        ),
                    )
                }
                add(
                    SheetAction(
                        label = stringResource(R.string.ops_details),
                        icon = Icons.Rounded.Info,
                        onClick = { detailsEntry = entry },
                    ),
                )
            }
            PolarisActionSheet(
                title = entry.name,
                subtitle = entry.path,
                actions = actions,
                onDismiss = { opsEntry = null },
            )
        }

        detailsEntry?.let { entry ->
            val file = entry.path?.let { File(it) }
            val msg = buildString {
                append(entry.name).append('\n')
                append(if (entry.isDir) getString(R.string.kind_folder) else entry.kindLabel.ifEmpty { "file" }).append('\n')
                if (file != null) {
                    append(file.absolutePath).append('\n')
                    if (!entry.isDir) append(ErrorCatalog.formatBytes(entry.size)).append('\n')
                    append(dfmt.format(Date(if (entry.time > 0) entry.time else file.lastModified())))
                } else {
                    append(ErrorCatalog.formatBytes(entry.size)).append('\n').append(dfmt.format(Date(entry.time)))
                }
            }
            AlertDialog(
                onDismissRequest = { detailsEntry = null },
                shape = RoundedCornerShape(28.dp),
                title = {
                    Text(
                        text = stringResource(R.string.details_title),
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                    )
                },
                text = { Text(msg, style = MaterialTheme.typography.bodyMedium) },
                confirmButton = {
                    Button(onClick = { detailsEntry = null }) { Text("OK") }
                },
            )
        }

        renameEntryState?.let { entry ->
            PolarisInputDialog(
                title = stringResource(R.string.ops_rename),
                initialValue = entry.name,
                placeholder = stringResource(R.string.input_name),
                onConfirm = { newName ->
                    renameEntryState = null
                    if (newName.isEmpty() || newName == entry.name || entry.path == null) return@PolarisInputDialog
                    val target = File(entry.path).parentFile?.let { File(it, newName) } ?: return@PolarisInputDialog
                    if (target.exists()) {
                        toast(getString(R.string.name_exists))
                        return@PolarisInputDialog
                    }
                    val oldExt = entry.name.substringAfterLast('.', "")
                    val newExt = newName.substringAfterLast('.', "")
                    val extChanged = !entry.isDir && oldExt != newExt && (oldExt.isNotEmpty() || newExt.isNotEmpty())
                    if (extChanged) {
                        renameExtConfirm = RenameExtConfirm(entry, newName, oldExt, newExt)
                    } else {
                        performRename(entry, newName)
                    }
                },
                onDismiss = { renameEntryState = null },
            )
        }

        renameExtConfirm?.let { pending ->
            PolarisConfirmDialog(
                title = stringResource(R.string.ops_rename),
                message = stringResource(
                    R.string.rename_ext_confirm,
                    pending.oldExt.ifEmpty { "—" },
                    pending.newExt.ifEmpty { "—" },
                ),
                confirmLabel = "OK",
                onConfirm = {
                    renameExtConfirm = null
                    performRename(pending.entry, pending.newName)
                },
                onDismiss = { renameExtConfirm = null },
            )
        }

        deleteSingleEntry?.let { entry ->
            PolarisConfirmDialog(
                title = stringResource(R.string.ops_delete),
                message = stringResource(R.string.delete_confirm, entry.name),
                confirmLabel = stringResource(R.string.ops_delete),
                destructive = true,
                onConfirm = {
                    deleteSingleEntry = null
                    val path = entry.path ?: return@PolarisConfirmDialog
                    Thread {
                        val f = File(path)
                        val ok = if (f.isDirectory) f.deleteRecursively() else f.delete()
                        runOnUiThread {
                            toast(getString(if (ok) R.string.deleted_ok else R.string.toast_cant_open, entry.name))
                            if (ok) reload()
                        }
                    }.start()
                },
                onDismiss = { deleteSingleEntry = null },
            )
        }

        if (confirmDeleteMulti) {
            val paths = selection.keys.toList()
            PolarisConfirmDialog(
                title = stringResource(R.string.sel_delete),
                message = stringResource(R.string.confirm_delete_multi, paths.size),
                confirmLabel = stringResource(R.string.sel_delete),
                destructive = true,
                onConfirm = {
                    confirmDeleteMulti = false
                    Thread {
                        val ok = paths.all { p ->
                            val f = File(p)
                            if (f.isDirectory) f.deleteRecursively() else f.delete()
                        }
                        runOnUiThread {
                            toast(getString(if (ok) R.string.op_done else R.string.op_failed))
                            reload()
                        }
                    }.start()
                },
                onDismiss = { confirmDeleteMulti = false },
            )
        }

        if (showNewSheet) {
            PolarisActionSheet(
                title = titleText,
                actions = listOf(
                    SheetAction(
                        label = stringResource(R.string.new_folder),
                        icon = Icons.Rounded.CreateNewFolder,
                        onClick = { newItemIsDir = true },
                    ),
                    SheetAction(
                        label = stringResource(R.string.new_file),
                        icon = Icons.AutoMirrored.Rounded.NoteAdd,
                        onClick = { newItemIsDir = false },
                    ),
                ),
                onDismiss = { showNewSheet = false },
            )
        }

        newItemIsDir?.let { isDir ->
            val dirPath = browserPath
            if (dirPath != null) {
                PolarisInputDialog(
                    title = stringResource(if (isDir) R.string.new_folder else R.string.new_file),
                    initialValue = "new_${System.currentTimeMillis() / 1000}",
                    placeholder = stringResource(R.string.input_name),
                    onConfirm = { name ->
                        newItemIsDir = null
                        if (name.isEmpty()) return@PolarisInputDialog
                        val target = File(File(dirPath), name)
                        if (target.exists()) {
                            toast(getString(R.string.name_exists))
                        } else {
                            val ok = if (isDir) target.mkdirs() else runCatching { target.createNewFile() }.getOrDefault(false)
                            toast(getString(if (ok) R.string.created_ok else R.string.toast_cant_open, name))
                            if (ok) reload()
                        }
                    },
                    onDismiss = { newItemIsDir = null },
                )
            }
        }

        copyMoveTarget?.let { isMove ->
            PolarisFolderPickerSheet(
                title = stringResource(R.string.pick_folder_title),
                confirmLabel = stringResource(R.string.pick_here),
                onPick = { dst ->
                    copyMoveTarget = null
                    executeCopyMove(dst, isMove)
                },
                onDismiss = { copyMoveTarget = null },
            )
        }
    }

    @Composable
    private fun FileGridCard(
        entry: Entry,
        selected: Boolean,
        onClick: () -> Unit,
        onLongClick: () -> Unit,
        onMoreClick: () -> Unit,
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = if (selected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PolarisFileThumb(
                        name = entry.name,
                        path = entry.path,
                        isDir = entry.isDir,
                        thumbKey = entry.thumbKey,
                        selected = selected,
                        size = 48.dp,
                        cornerRadius = 14.dp,
                    )
                    IconButton(onClick = onMoreClick) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.more_actions))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subOf(entry),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    @Composable
    private fun BrowserCompressBar(onCompress: (CreateFormat) -> Unit) {
        var selectedFormatName by rememberSaveable { mutableStateOf(CreateFormat.ZIP.name) }
        var expanded by remember { mutableStateOf(false) }
        val formats = listOf(
            stringResource(R.string.compress_zip) to CreateFormat.ZIP,
            stringResource(R.string.compress_7z) to CreateFormat.SEVEN_Z,
            stringResource(R.string.compress_tgz) to CreateFormat.TAR_GZ,
        )
        val selectedFormat = formats.first { it.second.name == selectedFormatName }
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                SplitButtonLayout(
                    leadingButton = {
                        SplitButtonDefaults.TonalLeadingButton(onClick = { onCompress(selectedFormat.second) }) {
                            Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(selectedFormat.first, maxLines = 2)
                        }
                    },
                    trailingButton = {
                        Box {
                            SplitButtonDefaults.TonalTrailingButton(
                                checked = expanded,
                                onCheckedChange = { expanded = it },
                            ) {
                                Icon(Icons.Rounded.ArrowDropDown, contentDescription = stringResource(R.string.archive_format))
                            }
                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                formats.forEach { (label, format) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = { selectedFormatName = format.name; expanded = false },
                                    )
                                }
                            }
                        }
                    },
                )
            }
        }
    }

    @Composable
    private fun SelectionBottomBar(
        selectedCount: Int,
        onSelectAll: () -> Unit,
        onCopy: () -> Unit,
        onMove: () -> Unit,
        onDelete: () -> Unit,
        onRename: () -> Unit,
        onCompress: () -> Unit,
        onShare: () -> Unit,
        onExit: () -> Unit,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SelectionActionButton(stringResource(R.string.sel_all), Icons.Rounded.SelectAll, true, onSelectAll, Modifier.weight(1f))
                    SelectionActionButton(stringResource(R.string.sel_copy), Icons.Rounded.ContentCopy, selectedCount > 0, onCopy, Modifier.weight(1f))
                    SelectionActionButton(stringResource(R.string.sel_move), Icons.AutoMirrored.Rounded.DriveFileMove, selectedCount > 0, onMove, Modifier.weight(1f))
                    SelectionActionButton(stringResource(R.string.sel_delete), Icons.Rounded.Delete, selectedCount > 0, onDelete, Modifier.weight(1f), destructive = true)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SelectionActionButton(stringResource(R.string.sel_rename), Icons.Rounded.DriveFileRenameOutline, selectedCount == 1, onRename, Modifier.weight(1f))
                    SelectionActionButton(stringResource(R.string.sel_compress), Icons.Rounded.FolderZip, selectedCount > 0, onCompress, Modifier.weight(1f))
                    SelectionActionButton(stringResource(R.string.sel_share), Icons.Rounded.Share, selectedCount > 0, onShare, Modifier.weight(1f))
                    OutlinedButton(
                        onClick = onExit,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(R.string.sel_exit),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun SelectionActionButton(
        label: String,
        icon: ImageVector,
        enabled: Boolean,
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
        destructive: Boolean = false,
    ) {
        FilledTonalButton(
            onClick = onClick,
            enabled = enabled,
            colors = if (destructive) {
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                )
            } else {
                ButtonDefaults.filledTonalButtonColors()
            },
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
            modifier = modifier,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    private fun toggleSelect(e: Entry) {
        val p = e.path ?: return
        if (selection.containsKey(p)) selection.remove(p) else selection[p] = e
    }

    private fun selectAll(visibleEntries: List<Entry>) {
        visibleEntries.forEach { e -> e.path?.let { selection[it] = e } }
    }

    private fun executeCopyMove(dst: File, move: Boolean) {
        val paths = selection.keys.toList()
        Thread {
            var ok = true
            for (p in paths) {
                val src = File(p)
                ok = ok && runCatching {
                    if (move) {
                        src.renameTo(File(dst, src.name)) || (copyRec(src, dst) && src.deleteRecursively())
                    } else {
                        copyRec(src, dst)
                    }
                }.getOrDefault(false)
            }
            runOnUiThread {
                toast(getString(if (ok) R.string.op_done else R.string.op_failed))
                reload()
            }
        }.start()
    }

    private fun performRename(entry: Entry, newName: String) {
        val path = entry.path ?: return
        val target = File(path).parentFile?.let { File(it, newName) } ?: return
        if (File(path).renameTo(target)) {
            toast(getString(R.string.renamed_ok))
            reload()
        } else {
            toast(getString(R.string.op_failed))
        }
    }

    private fun copyRec(src: File, dstDir: File): Boolean = try {
        val target = File(dstDir, src.name)
        if (src.isDirectory) {
            target.mkdirs()
            src.listFiles()?.all { copyRec(it, target) } ?: true
        } else {
            target.parentFile?.mkdirs()
            if (target.exists()) target.delete()
            src.copyTo(target, overwrite = true).length() >= 0
        }
    } catch (t: Throwable) {
        false
    }

    private fun opCompressSelected() {
        val paths = selection.keys.map { File(it) }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val out = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "selected_$stamp.zip")
        toast(getString(R.string.compress_started, out.name))
        Thread {
            val job = ObjectGraph.compressor.submit(
                CompressRequest(
                    source = PathsCompressSource(paths),
                    output = AndroidFileArchiveOutput(out),
                    format = CreateFormat.ZIP,
                ),
            )
            val r = runBlocking { job.await() }
            if (r !is ExtractResult.Completed) {
                runCatching { File(out.parentFile, out.name + ".part").delete() }
            }
            runOnUiThread {
                toast(getString(if (r is ExtractResult.Completed) R.string.compress_done else R.string.op_failed, out.name))
                if (r is ExtractResult.Completed) reload()
            }
        }.start()
    }

    private fun opShareSelected() {
        val files = selection.keys.filter { File(it).isFile }
        if (files.isEmpty()) {
            toast(getString(R.string.share_none))
            return
        }
        val uris = ArrayList<Uri>(files.size)
        for (p in files) {
            runCatching { uris.add(FileProvider.getUriForFile(this, "$packageName.fileprovider", File(p))) }
        }
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            type = "*/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { startActivity(Intent.createChooser(intent, getString(R.string.sel_share))) }
            .onFailure { toast(getString(R.string.share_none)) }
    }

    private fun copyPath(path: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("path", path))
        toast(getString(R.string.copied))
    }

    private fun reload() {
        reloadJob?.cancel()
        isLoading = true
        loadError = false
        reloadJob = lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { loadEntries() }
            }
            val selectedPaths = selection.keys + restoredSelection
            items = result.getOrDefault(emptyList())
            selection.clear()
            items.forEach { entry -> if (entry.path in selectedPaths) selection[entry.path!!] = entry }
            restoredSelection = emptySet()
            loadError = result.isFailure
            isLoading = false
        }
    }

    private fun loadEntries(): List<Entry> = when (mode) {
        "archives" -> ArchiveScanner.scanRoots(this).map {
            val extracted = ExtractHistory.lookup(this, it.file.absolutePath)
            Entry(
                it.name,
                it.file.absolutePath,
                null,
                it.size,
                it.lastModified,
                false,
                "📦",
                if (extracted != null) getString(R.string.extracted_badge) else getString(R.string.cat_archives),
            )
        }
        "download" -> FileItems.netdiskDownloads(500)
        "images" -> FileItems.images(this)
        "video" -> FileItems.videos(this)
        "audio" -> FileItems.audio(this)
        "docs" -> FileItems.docs(this)
        "apk" -> FileItems.apks(this)
        "recent" -> FileItems.recentMixed(this)
        "browser" -> FileItems.listDir(File(browserPath!!), archiveOnly = false)
        else -> emptyList()
    }

    private fun isTextName(name: String): Boolean {
        val lower = name.lowercase()
        return listOf(".txt", ".log", ".md", ".xml", ".json", ".csv", ".html", ".htm", ".py", ".java", ".kt", ".c", ".cpp", ".h", ".sh", ".properties", ".ini", ".conf", ".yaml", ".yml", ".js", ".ts", ".css")
            .any { lower.endsWith(it) }
    }

    private fun openEditor(file: File) {
        startActivity(Intent(this, TextEditorActivity::class.java).putExtra(TextEditorActivity.EXTRA_PATH, file.absolutePath))
    }

    private fun toggleLayout() {
        dualMode = !dualMode
        getSharedPreferences("ui", MODE_PRIVATE).edit().putBoolean("dual", dualMode).apply()
    }

    private fun subOf(e: Entry): String = when {
        e.isDir -> getString(R.string.kind_folder)
        e.kindLabel.startsWith(getString(R.string.extracted_badge).substringBefore(" ·")) ->
            "${e.kindLabel} · ${ErrorCatalog.formatBytes(e.size)}"
        else -> buildString {
            append(if (e.kindLabel.isNotEmpty()) "${e.kindLabel} · " else "")
            append(ErrorCatalog.formatBytes(e.size))
            if (e.time > 0) append(" · ").append(dfmt.format(Date(e.time)))
        }
    }

    private fun onEntry(e: Entry) {
        FileOpener.open(this, e.name, e.path, e.uri, isDirHint = e.isDir)
    }

    private fun startCompress(dir: File, format: CreateFormat) {
        val out = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "${dir.name}.${format.extension}",
        )
        ObjectGraph.resetJobState()
        val request = OneTimeWorkRequestBuilder<CompressWorker>()
            .setInputData(
                workDataOf(
                    CompressWorker.KEY_SRC_PATH to dir.absolutePath,
                    CompressWorker.KEY_OUT_PATH to out.absolutePath,
                    CompressWorker.KEY_FORMAT to format.name,
                ),
            )
            .build()
        WorkManager.getInstance(this).enqueue(request)
        ObjectGraph.lastAction = "compress"
        toast(getString(R.string.toast_compressing, out.name))
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val EXTRA_MODE = "mode"
        const val EXTRA_PATH = "path"
    }
}
