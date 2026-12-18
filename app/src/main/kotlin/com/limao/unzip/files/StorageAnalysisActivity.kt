@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.limao.unzip.files

import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import com.limao.unzip.R
import com.limao.unzip.engine.error.ErrorCatalog
import com.limao.unzip.ui.PolarisActionSheet
import com.limao.unzip.ui.PolarisConfirmDialog
import com.limao.unzip.ui.PolarisEmptyState
import com.limao.unzip.ui.PolarisFileThumb
import com.limao.unzip.ui.PolarisInputDialog
import com.limao.unzip.ui.PolarisLoadingState
import com.limao.unzip.ui.PolarisM3ETheme
import com.limao.unzip.ui.SheetAction
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class StorageAnalysisActivity : AppCompatActivity() {

    private var currentDir by mutableStateOf(Environment.getExternalStorageDirectory())
    private var items by mutableStateOf<List<Item>>(emptyList())
    private var scanning by mutableStateOf(false)
    private var showListMode by mutableStateOf(false)
    private var scanJob: Job? = null

    data class Item(val path: String, val name: String, val size: Long, val isDir: Boolean)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        currentDir = savedInstanceState?.getString("current_dir")?.let(::File) ?: currentDir
        enableEdgeToEdge()
        setContent {
            PolarisM3ETheme {
                StorageAnalysisScreen()
            }
        }
        rescan()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("current_dir", currentDir.absolutePath)
        super.onSaveInstanceState(outState)
    }

    @Composable
    private fun StorageAnalysisScreen() {
        var selectedFile by remember { mutableStateOf<Pair<File, Long>?>(null) }
        var renameFile by remember { mutableStateOf<File?>(null) }
        var deleteFile by remember { mutableStateOf<File?>(null) }

        val rootPath = remember { Environment.getExternalStorageDirectory().absolutePath }
        val canGoUp = currentDir.absolutePath != rootPath && currentDir.parentFile != null

        BackHandler(enabled = canGoUp) {
            goUp()
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { finish() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.navigate_back))
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.cat_analysis),
                                style = MaterialTheme.typography.titleLargeEmphasized,
                                maxLines = 1,
                            )
                            Text(
                                text = currentDir.absolutePath,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.StartEllipsis,
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { showListMode = !showListMode }) {
                            Icon(
                                imageVector = if (showListMode) Icons.Rounded.GridView else Icons.Rounded.ViewAgenda,
                                contentDescription = stringResource(if (showListMode) R.string.view_grid else R.string.view_list),
                            )
                        }
                        if (canGoUp) {
                            IconButton(onClick = ::goUp) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = stringResource(R.string.pick_up))
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                when {
                    scanning -> PolarisLoadingState(
                        label = stringResource(R.string.preparing),
                        modifier = Modifier.align(Alignment.Center),
                    )
                    items.isEmpty() -> PolarisEmptyState(
                        icon = Icons.Rounded.FolderOff,
                        title = stringResource(R.string.list_none),
                        modifier = Modifier.align(Alignment.Center),
                    )
                    showListMode -> LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(items, key = { _, it -> it.path }) { idx, item ->
                            SegmentedListItem(
                                onClick = {
                                    val f = File(item.path)
                                    if (f.isDirectory) {
                                        currentDir = f
                                        rescan()
                                    } else {
                                        selectedFile = f to item.size
                                    }
                                },
                                onLongClick = { openInBrowser(item.path) },
                                shapes = ListItemDefaults.segmentedShapes(index = idx, count = items.size),
                                colors = ListItemDefaults.segmentedColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                ),
                                leadingContent = {
                                    PolarisFileThumb(name = item.name, path = item.path, isDir = item.isDir)
                                },
                                trailingContent = {
                                    Text(
                                        text = ErrorCatalog.formatBytes(item.size),
                                        style = MaterialTheme.typography.labelLargeEmphasized,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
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
                    else -> Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                            .clip(RoundedCornerShape(24.dp)),
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                TreemapView(ctx).apply {
                                    onBlockClick = { block ->
                                        val f = File(block.path)
                                        if (f.isDirectory) {
                                            currentDir = f
                                            rescan()
                                        } else {
                                            selectedFile = f to block.size
                                        }
                                    }
                                    onBlockLongClick = { block -> openInBrowser(block.path) }
                                }
                            },
                            update = { view -> view.show(items) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        selectedFile?.let { (file, size) ->
            PolarisActionSheet(
                title = file.name,
                subtitle = "${ErrorCatalog.formatBytes(size)} · ${file.absolutePath}",
                actions = listOf(
                    SheetAction(
                        label = stringResource(R.string.ops_open),
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        onClick = { openInBrowser(if (file.isDirectory) file.absolutePath else currentDir.absolutePath) },
                    ),
                    SheetAction(
                        label = stringResource(R.string.ops_rename),
                        icon = Icons.Rounded.DriveFileRenameOutline,
                        onClick = { renameFile = file },
                    ),
                    SheetAction(
                        label = stringResource(R.string.ops_delete),
                        icon = Icons.Rounded.Delete,
                        destructive = true,
                        onClick = { deleteFile = file },
                    ),
                ),
                onDismiss = { selectedFile = null },
            )
        }

        renameFile?.let { file ->
            PolarisInputDialog(
                title = stringResource(R.string.ops_rename),
                initialValue = file.name,
                placeholder = stringResource(R.string.input_name),
                onConfirm = { newName ->
                    renameFile = null
                    val target = file.parentFile?.let { File(it, newName) }
                    if (newName.isNotEmpty() && target != null && !target.exists() && file.renameTo(target)) {
                        Toast.makeText(this, getString(R.string.renamed_ok), Toast.LENGTH_SHORT).show()
                        rescan()
                    } else {
                        Toast.makeText(this, getString(R.string.name_exists), Toast.LENGTH_SHORT).show()
                    }
                },
                onDismiss = { renameFile = null },
            )
        }

        deleteFile?.let { file ->
            PolarisConfirmDialog(
                title = stringResource(R.string.ops_delete),
                message = stringResource(R.string.delete_confirm, file.name),
                confirmLabel = stringResource(R.string.ops_delete),
                destructive = true,
                onConfirm = {
                    deleteFile = null
                    Thread {
                        val ok = if (file.isDirectory) file.deleteRecursively() else file.delete()
                        runOnUiThread {
                            Toast.makeText(
                                this,
                                getString(if (ok) R.string.deleted_ok else R.string.op_failed),
                                Toast.LENGTH_SHORT,
                            ).show()
                            if (ok) rescan()
                        }
                    }.start()
                },
                onDismiss = { deleteFile = null },
            )
        }
    }

    private fun openInBrowser(path: String) {
        val file = File(path)
        val directory = if (file.isDirectory) file else file.parentFile ?: currentDir
        runCatching {
            startActivity(
                Intent(this, FileListActivity::class.java).apply {
                    putExtra(FileListActivity.EXTRA_MODE, "browser")
                    putExtra(FileListActivity.EXTRA_PATH, directory.absolutePath)
                },
            )
        }
    }

    private fun goUp() {
        val parent = currentDir.parentFile ?: return
        if (parent.absolutePath == "/storage/emulated") return
        currentDir = parent
        rescan()
    }

    private fun rescan() {
        scanJob?.cancel()
        scanning = true
        val dir = currentDir
        scanJob = lifecycleScope.launch {
            items = withContext(Dispatchers.IO) {
                runCatching {
                    dir.listFiles()
                        ?.filter { !it.name.startsWith(".") }
                        ?.map { Item(it.absolutePath, it.name, dirSize(it, 0), it.isDirectory) }
                        ?.sortedByDescending { it.size }
                        ?.take(40)
                        ?: emptyList()
                }.getOrDefault(emptyList())
            }
            scanning = false
        }
    }

    private fun dirSize(f: File, depth: Int): Long {
        if (depth > 8) return 0
        if (f.isFile) return f.length()
        var sum = 0L
        val kids = runCatching { f.listFiles() }.getOrNull() ?: return 0
        for (k in kids) {
            sum += dirSize(k, depth + 1)
            if (sum > MAX_ITEM_BYTES) break
        }
        return sum
    }

    /** treemap 自绘：按大小占比切分矩形，色相按序分布。 */
    class TreemapView(context: android.content.Context) : View(context) {

        data class Block(val rect: RectF, val path: String, val name: String, val size: Long, val color: Int)

        var blocks: List<Block> = emptyList()
        var onBlockClick: ((Block) -> Unit)? = null
        var onBlockLongClick: ((Block) -> Unit)? = null
        private var pending: List<Item>? = null

        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFFFFF.toInt() }

        fun show(items: List<Item>) {
            pending = items
            recalc()
        }

        private fun recalc() {
            val items = pending ?: return
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 10f || h <= 10f) return
            pending = null
            val positive = items.filter { it.size > 0 }
            val laid = layout(positive.map { it.path to it.size }, 3f, 3f, w - 6f, h - 6f)
            blocks = laid.mapNotNull { (rect, path) ->
                val item = positive.firstOrNull { it.path == path } ?: return@mapNotNull null
                val idx = positive.indexOf(item)
                val hue = (idx * 53f) % 360f
                Block(rect, path, item.name, item.size, Color.HSVToColor(floatArrayOf(hue, 0.55f, 0.78f)))
            }
            invalidate()
        }

        /** slice-and-dice：按占比沿长边递归切分。 */
        private fun layout(
            items: List<Pair<String, Long>>,
            x: Float, y: Float, w: Float, h: Float,
        ): List<Pair<RectF, String>> {
            if (items.isEmpty() || w <= 0f || h <= 0f) return emptyList()
            if (items.size == 1) {
                return listOf(RectF(x + 2f, y + 2f, x + w - 2f, y + h - 2f) to items[0].first)
            }
            val total = items.sumOf { it.second }.coerceAtLeast(1L)
            val first = items[0]
            val rest = items.drop(1)
            val frac = first.second.toFloat() / total
            val out = ArrayList<Pair<RectF, String>>()
            if (w >= h) {
                val split = w * frac
                out += layout(listOf(first), x, y, split, h)
                out += layout(rest, x + split, y, w - split, h)
            } else {
                val split = h * frac
                out += layout(listOf(first), x, y, w, split)
                out += layout(rest, x, y + split, w, h - split)
            }
            return out
        }

        override fun onDraw(canvas: Canvas) {
            if (pending != null && width > 10) recalc()
            super.onDraw(canvas)
            for (b in blocks) {
                fill.color = b.color
                canvas.drawRect(b.rect, fill)
                canvas.drawRect(b.rect.left, b.rect.top, b.rect.right, b.rect.top + 4f, edge)
                if (b.rect.width() > 96f && b.rect.height() > 64f) {
                    textPaint.textSize = if (b.rect.width() > 280f) 30f else 22f
                    subPaint.textSize = if (b.rect.width() > 280f) 24f else 19f
                    canvas.drawText(b.name.take(14), b.rect.left + 12f, b.rect.top + textPaint.textSize + 10f, textPaint)
                    canvas.drawText(ErrorCatalog.formatBytes(b.size), b.rect.left + 12f, b.rect.top + textPaint.textSize + subPaint.textSize + 18f, subPaint)
                }
            }
        }

        override fun performClick(): Boolean = super.performClick()

        var longPressDetected = false
        private val longPressRunnable = Runnable {
            longPressDetected = true
            val event = lastDownEvent ?: return@Runnable
            val b = blocks.firstOrNull { it.rect.contains(event.x, event.y) } ?: return@Runnable
            onBlockLongClick?.invoke(b)
        }
        private var lastDownEvent: android.view.MotionEvent? = null

        override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    lastDownEvent = android.view.MotionEvent.obtain(event)
                    longPressDetected = false
                    postDelayed(longPressRunnable, 500)
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    if (longPressDetected) return true
                    // 手指移动超过 touch slop 则取消长按
                    val down = lastDownEvent
                    if (down != null) {
                        val dx = event.x - down.x
                        val dy = event.y - down.y
                        if (dx * dx + dy * dy > 100) { // ~10dp²
                            removeCallbacks(longPressRunnable)
                        }
                    }
                }
                android.view.MotionEvent.ACTION_UP -> {
                    removeCallbacks(longPressRunnable)
                    if (!longPressDetected) {
                        val b = blocks.firstOrNull { it.rect.contains(event.x, event.y) }
                        if (b != null) {
                            performClick()
                            onBlockClick?.invoke(b)
                        }
                    }
                    longPressDetected = false
                    lastDownEvent?.recycle()
                    lastDownEvent = null
                }
                android.view.MotionEvent.ACTION_CANCEL -> {
                    removeCallbacks(longPressRunnable)
                    longPressDetected = false
                    lastDownEvent?.recycle()
                    lastDownEvent = null
                }
            }
            return true
        }
    }

    companion object {
        private const val MAX_ITEM_BYTES = 8L * 1024 * 1024 * 1024
    }
}
