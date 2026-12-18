@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.limao.unzip.files

import android.content.Intent
import android.content.pm.PackageInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import com.limao.unzip.R
import com.limao.unzip.ui.PolarisConfirmDialog
import com.limao.unzip.ui.PolarisM3ETheme
import java.io.File

class ApkInstallActivity : AppCompatActivity() {

    private lateinit var file: File
    private var installing by mutableStateOf(false)
    private var done by mutableStateOf(false)
    private var parsedValid by mutableStateOf(false)
    private var pkgName: String? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var watchdogRunning = false
    private var launchTime = 0L

    private var appIconBitmap by mutableStateOf<Bitmap?>(null)
    private var appName by mutableStateOf("")
    private var appInfo by mutableStateOf("")
    private var statusText by mutableStateOf("")
    private var waitingUnknownPerm by mutableStateOf(false)
    private var showPermDialog by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val path = intent.getStringExtra(EXTRA_PATH) ?: run { finish(); return }
        file = File(path)
        appName = file.name
        statusText = getString(R.string.apk_scanning, file.length() / 1024)

        setContent {
            PolarisM3ETheme {
                ApkInstallScreen()
            }
        }
        parseApk(path)
    }

    @Composable
    private fun ApkInstallScreen() {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { finish() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                        }
                    },
                    title = {
                        Text(
                            text = stringResource(R.string.apk_install_title),
                            style = MaterialTheme.typography.titleLargeEmphasized,
                        )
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
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        val bmp = appIconBitmap
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(MaterialShapes.Square.toShape())
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Android,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(44.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        Text(
                            text = appName,
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        if (appInfo.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = appInfo,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        if (installing) {
                            Spacer(Modifier.height(18.dp))
                            LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                        } else if (done) {
                            Spacer(Modifier.height(22.dp))
                            Button(
                                onClick = ::openInstalledApp,
                                contentPadding = PaddingValues(horizontal = 32.dp, vertical = 14.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.apk_open_btn),
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                )
                            }
                        } else if (parsedValid) {
                            Spacer(Modifier.height(22.dp))
                            Button(
                                onClick = ::startInstall,
                                contentPadding = PaddingValues(horizontal = 32.dp, vertical = 14.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.apk_install_btn),
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showPermDialog) {
            PolarisConfirmDialog(
                title = stringResource(R.string.apk_install_title),
                message = stringResource(R.string.apk_need_perm),
                confirmLabel = stringResource(R.string.apk_grant),
                onConfirm = {
                    showPermDialog = false
                    waitingUnknownPerm = true
                    runCatching {
                        startActivity(
                            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                                .setData(Uri.parse("package:$packageName")),
                        )
                    }.onFailure {
                        runCatching {
                            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES))
                        }
                    }
                },
                onDismiss = { showPermDialog = false },
            )
        }
    }

    private fun parseApk(path: String) {
        Thread {
            val pm = packageManager
            val pi: PackageInfo? = runCatching { pm.getPackageArchiveInfo(path, 0) }.getOrNull()
            var label: String? = null
            var ver: String? = null
            var bmp: Bitmap? = null
            if (pi != null) {
                pi.applicationInfo?.sourceDir = path
                pi.applicationInfo?.publicSourceDir = path
                label = runCatching { pi.applicationInfo?.loadLabel(pm)?.toString() }.getOrNull()
                val drawable = runCatching { pi.applicationInfo?.loadIcon(pm) }.getOrNull()
                bmp = runCatching { drawable?.toBitmap(192, 192) }.getOrNull()
                    ?: runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
                ver = pi.versionName ?: ""
                pkgName = pi.packageName
            }
            runOnUiThread {
                if (pi == null) {
                    appName = file.name
                    statusText = getString(R.string.apk_unknown)
                    parsedValid = false
                    return@runOnUiThread
                }
                appIconBitmap = bmp
                appName = label ?: file.name
                appInfo = buildString {
                    append(getString(R.string.apk_ver, ver ?: "—"))
                    append(" · ")
                    append(fmtSize(file.length()))
                    pkgName?.let { append("\n$it") }
                }
                statusText = getString(R.string.apk_ready)
                parsedValid = true
            }
        }.start()
    }

    override fun onResume() {
        super.onResume()
        if (waitingUnknownPerm) {
            waitingUnknownPerm = false
            startInstall()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        done = true
        mainHandler.removeCallbacksAndMessages(null)
    }

    private fun startInstall() {
        if (installing) return
        if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            statusText = getString(R.string.apk_need_perm)
            showPermDialog = true
            return
        }
        installing = true
        statusText = getString(R.string.apk_installing)

        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val started = runCatching { startActivity(intent) }.isSuccess
        if (started) {
            launchTime = System.currentTimeMillis()
            startWatchdog()
        } else {
            showFailure(getString(R.string.apk_unknown))
        }
    }

    private fun startWatchdog() {
        if (watchdogRunning) return
        watchdogRunning = true
        val pkg = pkgName
        val check = object : Runnable {
            override fun run() {
                if (done) return
                val installed = pkg != null && runCatching {
                    packageManager.getPackageInfo(pkg, 0)
                    true
                }.getOrDefault(false)
                if (installed) {
                    onInstallDone()
                    return
                }
                if (System.currentTimeMillis() - launchTime > 600_000) {
                    watchdogRunning = false
                    showFailure("")
                    return
                }
                mainHandler.postDelayed(this, 2000)
            }
        }
        check.run()
    }

    private fun showFailure(msg: String) {
        installing = false
        statusText = getString(R.string.apk_failed) + if (msg.isNotEmpty()) "\n$msg" else ""
    }

    private fun onInstallDone() {
        if (done) return
        done = true
        installing = false
        statusText = getString(R.string.apk_done)
        Toast.makeText(this, R.string.apk_done, Toast.LENGTH_SHORT).show()
    }

    private fun openInstalledApp() {
        val launch = pkgName?.let { packageManager.getLaunchIntentForPackage(it) }
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { startActivity(launch) }
                .onFailure { Toast.makeText(this, R.string.op_failed, Toast.LENGTH_SHORT).show() }
        } else {
            Toast.makeText(this, R.string.op_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun fmtSize(bytes: Long): String = when {
        bytes >= 1 shl 20 -> "%.1f MB".format(bytes / 1048576f)
        bytes >= 1 shl 10 -> "%d KB".format(bytes / 1024)
        else -> "$bytes B"
    }

    companion object {
        const val EXTRA_PATH = "path"
    }
}
