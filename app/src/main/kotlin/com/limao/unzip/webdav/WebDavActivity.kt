@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.limao.unzip.webdav

import android.media.MediaScannerConnection
import android.os.Bundle
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.limao.unzip.R
import com.limao.unzip.engine.error.ErrorCatalog
import com.limao.unzip.ui.PolarisActionSheet
import com.limao.unzip.ui.PolarisConfirmDialog
import com.limao.unzip.ui.PolarisEmptyState
import com.limao.unzip.ui.PolarisFileThumb
import com.limao.unzip.ui.PolarisLoadingState
import com.limao.unzip.ui.PolarisM3ETheme
import com.limao.unzip.ui.SheetAction
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WebDavActivity : AppCompatActivity() {

    private var client: WebDavClient? = null
    private val dfmt = SimpleDateFormat("yyyy/M/d", Locale.getDefault())

    private var currentPath by mutableStateOf("/")
    private var showForm by mutableStateOf(false)
    private var isLoading by mutableStateOf(false)
    private var statusMessage by mutableStateOf<String?>(null)
    private var entries by mutableStateOf<List<WebDavClient.DavEntry>>(emptyList())

    private var urlField by mutableStateOf("")
    private var userField by mutableStateOf("")
    private var passField by mutableStateOf("")

    private var downloadingName by mutableStateOf<String?>(null)
    private var downloadProgress by mutableFloatStateOf(-1f)
    private var downloadProgressText by mutableStateOf("")
    private var browseJob: Job? = null
    private var listedPath: String? = null

    private val downloadDir by lazy {
        File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "PolarisWebDav",
        ).apply { mkdirs() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("webdav", MODE_PRIVATE)
        urlField = prefs.getString("url", "") ?: ""
        userField = prefs.getString("user", "") ?: ""
        passField = prefs.getString("pass", "") ?: ""

        setContent {
            PolarisM3ETheme {
                WebDavScreen()
            }
        }

        val savedUrl = prefs.getString("url", null)
        if (savedUrl.isNullOrEmpty()) {
            showForm = true
            probeBridges()
        } else {
            autoConnect(savedInstanceState?.getString("current_path") ?: "/")
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("current_path", currentPath)
        super.onSaveInstanceState(outState)
    }

    @Composable
    private fun WebDavScreen() {
        var downloadConfirmEntry by remember { mutableStateOf<WebDavClient.DavEntry?>(null) }
        var actionEntry by remember { mutableStateOf<WebDavClient.DavEntry?>(null) }
        var deleteConfirmEntry by remember { mutableStateOf<WebDavClient.DavEntry?>(null) }
        var uploadTargetName by remember { mutableStateOf<String?>(null) }
        var showUploadPicker by remember { mutableStateOf(false) }

        BackHandler(enabled = currentPath != "/" && !showForm) {
            val trimmed = currentPath.trimEnd('/')
            val parent = trimmed.substringBeforeLast('/', "")
            currentPath = if (parent.isEmpty()) "/" else "$parent/"
            browse()
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                if (currentPath != "/" && !showForm) {
                                    val trimmed = currentPath.trimEnd('/')
                                    val parent = trimmed.substringBeforeLast('/', "")
                                    currentPath = if (parent.isEmpty()) "/" else "$parent/"
                                    browse()
                                } else {
                                    finish()
                                }
                            },
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.navigate_back))
                        }
                    },
                    title = {
                        Text(
                            text = "WebDAV $currentPath",
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.StartEllipsis,
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                val prefs = getSharedPreferences("webdav", MODE_PRIVATE)
                                urlField = prefs.getString("url", "") ?: ""
                                userField = prefs.getString("user", "") ?: ""
                                passField = prefs.getString("pass", "") ?: ""
                                showForm = !showForm
                            },
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.tab_mine))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                )
            },
            floatingActionButton = {
                if (!showForm && client != null) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            uploadTargetName = null
                            showUploadPicker = true
                        },
                        icon = { Icon(Icons.Rounded.Upload, contentDescription = null) },
                        text = { Text(stringResource(R.string.webdav_upload_btn)) },
                    )
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                statusMessage?.takeIf { it.isNotBlank() }?.let { msg ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }

                if (showForm) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedTextField(
                                value = urlField,
                                onValueChange = { urlField = it },
                                label = { Text(stringResource(R.string.webdav_url)) },
                                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = userField,
                                onValueChange = { userField = it },
                                label = { Text(stringResource(R.string.webdav_user)) },
                                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = passField,
                                onValueChange = { passField = it },
                                label = { Text(stringResource(R.string.webdav_pass)) },
                                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    val trimmed = urlField.trim()
                                    if (trimmed.isEmpty()) return@Button
                                    getSharedPreferences("webdav", MODE_PRIVATE).edit()
                                        .putString("url", trimmed)
                                        .putString("user", userField)
                                        .putString("pass", passField)
                                        .apply()
                                    autoConnect()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(vertical = 14.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.webdav_connect),
                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                )
                            }
                        }
                    }
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        when {
                            isLoading && entries.isEmpty() -> PolarisLoadingState(
                                label = stringResource(R.string.preparing),
                                modifier = Modifier.align(Alignment.Center),
                            )
                            entries.isEmpty() -> PolarisEmptyState(
                                icon = Icons.Rounded.CloudOff,
                                title = stringResource(R.string.list_none),
                                modifier = Modifier.align(Alignment.Center),
                            )
                            else -> LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 8.dp,
                                    bottom = 88.dp,
                                ),
                                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                itemsIndexed(entries, key = { _, e -> "${e.isDir}_${e.name}" }) { idx, entry ->
                                    SegmentedListItem(
                                        onClick = {
                                            if (entry.isDir) {
                                                currentPath = if (currentPath.endsWith("/")) {
                                                    "${currentPath}${entry.name}/"
                                                } else {
                                                    "$currentPath/${entry.name}/"
                                                }
                                                browse()
                                            } else {
                                                downloadConfirmEntry = entry
                                            }
                                        },
                                        onLongClick = { actionEntry = entry },
                                        shapes = ListItemDefaults.segmentedShapes(index = idx, count = entries.size),
                                        colors = ListItemDefaults.segmentedColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        ),
                                        leadingContent = {
                                            PolarisFileThumb(
                                                name = entry.name,
                                                path = null,
                                                isDir = entry.isDir,
                                            )
                                        },
                                        supportingContent = {
                                            Text(
                                                text = if (entry.isDir) {
                                                    stringResource(R.string.kind_folder)
                                                } else {
                                                    "${ErrorCatalog.formatBytes(entry.size)} · ${dfmt.format(Date(entry.mtime))}"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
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
            }
        }

        downloadConfirmEntry?.let { entry ->
            PolarisConfirmDialog(
                title = entry.name,
                message = "${ErrorCatalog.formatBytes(entry.size)}\n${stringResource(R.string.webdav_download_started)}Download/PolarisWebDav/${entry.name}",
                confirmLabel = "OK",
                onConfirm = {
                    downloadConfirmEntry = null
                    downloadEntry(entry)
                },
                onDismiss = { downloadConfirmEntry = null },
            )
        }

        actionEntry?.let { entry ->
            PolarisActionSheet(
                title = entry.name,
                actions = listOf(
                    SheetAction(
                        label = stringResource(R.string.webdav_upload_btn),
                        icon = Icons.Rounded.Upload,
                        onClick = {
                            uploadTargetName = entry.name
                            showUploadPicker = true
                        },
                    ),
                    SheetAction(
                        label = stringResource(R.string.ops_delete),
                        icon = Icons.Rounded.Delete,
                        destructive = true,
                        onClick = { deleteConfirmEntry = entry },
                    ),
                ),
                onDismiss = { actionEntry = null },
            )
        }

        deleteConfirmEntry?.let { entry ->
            PolarisConfirmDialog(
                title = stringResource(R.string.ops_delete),
                message = stringResource(R.string.webdav_delete_confirm, entry.name),
                confirmLabel = stringResource(R.string.ops_delete),
                destructive = true,
                onConfirm = {
                    deleteConfirmEntry = null
                    deleteEntry(entry)
                },
                onDismiss = { deleteConfirmEntry = null },
            )
        }

        if (showUploadPicker) {
            val localFiles = remember(showUploadPicker) {
                downloadDir.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() } ?: emptyList()
            }
            if (localFiles.isEmpty()) {
                LaunchedEffect(Unit) {
                    showUploadPicker = false
                    toast(getString(R.string.webdav_no_local))
                }
            } else {
                PolarisActionSheet(
                    title = stringResource(R.string.webdav_pick_local),
                    subtitle = downloadDir.absolutePath,
                    actions = localFiles.map { localFile ->
                        SheetAction(
                            label = localFile.name,
                            icon = Icons.Rounded.Upload,
                            onClick = { uploadFile(localFile, uploadTargetName ?: localFile.name) },
                        )
                    },
                    onDismiss = { showUploadPicker = false },
                )
            }
        }

        downloadingName?.let { name ->
            AlertDialog(
                onDismissRequest = {},
                shape = RoundedCornerShape(28.dp),
                title = {
                    Text(
                        text = stringResource(R.string.webdav_downloading),
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.MiddleEllipsis,
                        )
                        if (downloadProgress >= 0f) {
                            LinearWavyProgressIndicator(
                                progress = { downloadProgress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        Text(
                            text = downloadProgressText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {},
            )
        }
    }

    private fun probeBridges() {
        val candidates = listOf(
            "http://127.0.0.1:5244/dav/",
            "http://127.0.0.1:5244/",
            "http://10.0.2.2:5244/dav/",
        )
        val shortClient = OkHttpClient.Builder()
            .connectTimeout(600, TimeUnit.MILLISECONDS)
            .readTimeout(1200, TimeUnit.MILLISECONDS)
            .build()
        val first = AtomicReference<String>()
        val latch = CountDownLatch(candidates.size)
        for (url in candidates) {
            Thread {
                val code = runCatching {
                    shortClient.newCall(
                        Request.Builder().url(url).method("OPTIONS", null).build(),
                    ).execute().use { it.code }
                }.getOrDefault(-1)
                if (code != -1) first.compareAndSet(null, "$code|$url")
                latch.countDown()
            }.start()
        }
        Thread {
            latch.await()
            val hit = first.get() ?: run {
                runOnUiThread {
                    statusMessage = getString(R.string.webdav_none_found)
                }
                return@Thread
            }
            val code = hit.substringBefore("|").toInt()
            val url = hit.substringAfter("|")
            runOnUiThread {
                if (code == 200 || code == 207) {
                    getSharedPreferences("webdav", MODE_PRIVATE).edit().putString("url", url).apply()
                    urlField = url
                    statusMessage = getString(R.string.webdav_bridge_found, url)
                    autoConnect()
                } else {
                    statusMessage = getString(R.string.webdav_bridge_needauth, url)
                    urlField = url
                    showForm = true
                }
            }
        }.start()
    }

    private fun autoConnect(initialPath: String = "/") {
        val prefs = getSharedPreferences("webdav", MODE_PRIVATE)
        val url = prefs.getString("url", null) ?: return
        val user = prefs.getString("user", null)
        val pass = prefs.getString("pass", null)
        client = WebDavClient(url, user?.ifEmpty { null }, pass?.ifEmpty { null })
        currentPath = initialPath
        entries = emptyList()
        listedPath = null
        showForm = false
        browse()
    }

    private fun browse() {
        val c = client ?: return
        val path = currentPath
        browseJob?.cancel()
        if (listedPath != path) entries = emptyList()
        isLoading = true
        statusMessage = getString(R.string.preparing)
        browseJob = lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    c.list(path).sortedWith(
                        compareByDescending<WebDavClient.DavEntry> { it.isDir }.thenBy { it.name.lowercase() },
                    )
                }
            }
            isLoading = false
            if (result.isSuccess) {
                statusMessage = null
                entries = result.getOrThrow()
                listedPath = path
            } else {
                statusMessage = getString(R.string.webdav_list_error)
            }
        }
    }

    private fun downloadEntry(e: WebDavClient.DavEntry) {
        val c = client ?: return
        val remotePath = currentPath + e.name
        val base = e.name.substringBeforeLast('.')
        val ext = e.name.substringAfterLast('.', "")
        var out = File(downloadDir, e.name)
        var n = 1
        while (out.exists()) {
            out = if (ext.isEmpty()) File(downloadDir, "$base (${n++})") else File(downloadDir, "$base (${n++}).$ext")
        }

        downloadingName = e.name
        downloadProgress = -1f
        downloadProgressText = "0 KB"

        Thread {
            val result = runCatching {
                c.download(remotePath, out) { done, total ->
                    runOnUiThread {
                        if (total > 0) {
                            downloadProgress = (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                            downloadProgressText = "${ErrorCatalog.formatBytes(done)} / ${ErrorCatalog.formatBytes(total)}"
                        } else {
                            downloadProgress = -1f
                            downloadProgressText = ErrorCatalog.formatBytes(done)
                        }
                    }
                }
            }
            runOnUiThread {
                downloadingName = null
                if (result.isSuccess) {
                    MediaScannerConnection.scanFile(this, arrayOf(out.absolutePath), null, null)
                    Toast.makeText(
                        this,
                        getString(R.string.webdav_download_done) + "Download/PolarisWebDav/${out.name}",
                        Toast.LENGTH_LONG,
                    ).show()
                } else {
                    out.delete()
                    Toast.makeText(
                        this,
                        getString(R.string.op_failed) + "：${result.exceptionOrNull()?.message ?: ""}",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }.start()
    }

    private fun deleteEntry(e: WebDavClient.DavEntry) {
        val c = client ?: return
        val remotePath = currentPath + e.name
        Thread {
            val r = runCatching { c.delete(remotePath) }
            runOnUiThread {
                Toast.makeText(this, getString(if (r.isSuccess) R.string.deleted_ok else R.string.op_failed), Toast.LENGTH_SHORT).show()
                if (r.isSuccess) browse()
            }
        }.start()
    }

    private fun uploadFile(local: File, remoteName: String) {
        val c = client ?: return
        val remotePath = currentPath + remoteName
        Thread {
            val r = runCatching { c.upload(local, remotePath) }
            runOnUiThread {
                Toast.makeText(
                    this,
                    if (r.isSuccess) getString(R.string.webdav_upload_done) + remoteName
                    else getString(R.string.op_failed),
                    Toast.LENGTH_LONG,
                ).show()
                if (r.isSuccess) browse()
            }
        }.start()
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
