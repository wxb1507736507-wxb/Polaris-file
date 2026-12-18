@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.limao.unzip.files

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.limao.unzip.ObjectGraph
import com.limao.unzip.R
import com.limao.unzip.engine.api.ExtractResult
import com.limao.unzip.engine.api.ProgressBasis
import com.limao.unzip.engine.api.ProgressState
import com.limao.unzip.engine.api.basis
import com.limao.unzip.engine.error.ErrorCatalog
import com.limao.unzip.engine.error.ErrorId
import com.limao.unzip.ui.PolarisM3ETheme
import com.limao.unzip.worker.ExtractionWorker
import kotlinx.coroutines.launch
import java.util.UUID

class ProgressActivity : AppCompatActivity() {

    private var srcPath: String = ""
    private var dstPath: String = ""

    private var titleText by mutableStateOf("")
    private var percentValue by mutableIntStateOf(0)
    private var indeterminate by mutableStateOf(true)
    private var detailText by mutableStateOf("")
    private var isRunning by mutableStateOf(true)
    private var isCompleted by mutableStateOf(false)
    private var needsPassword by mutableStateOf(false)
    private var passwordField by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ObjectGraph.init(this)
        val name = intent.getStringExtra(EXTRA_NAME) ?: ""
        srcPath = intent.getStringExtra(EXTRA_SRC) ?: ""
        dstPath = intent.getStringExtra(EXTRA_DST) ?: ""
        titleText = if (name.isNotEmpty()) name else getString(R.string.progress_title)

        setContent {
            PolarisM3ETheme {
                ProgressDialogScreen()
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    ObjectGraph.activeProgress.collect { s ->
                        if (s == null || ObjectGraph.activeResult.value != null ||
                            (s.state != ProgressState.RUNNING && s.state != ProgressState.ABORTING)) return@collect
                        isRunning = true
                        needsPassword = false
                        val basis = s.basis()
                        val pct = when (basis) {
                            ProgressBasis.OUTPUT_BYTES -> (s.outputBytesDone * 100 / s.outputBytesTotal).toInt()
                            ProgressBasis.ENTRY_COUNT -> (s.entriesDone * 100 / s.entriesTotal).toInt()
                            else -> 0
                        }
                        indeterminate = basis == ProgressBasis.INDETERMINATE
                        percentValue = pct.coerceIn(0, 100)
                        detailText = buildString {
                            if (s.outputBytesTotal > 0) {
                                append(ErrorCatalog.formatBytes(s.outputBytesDone))
                                append(" / ")
                                append(ErrorCatalog.formatBytes(s.outputBytesTotal))
                            }
                            if (s.entriesTotal > 0) {
                                if (isNotEmpty()) append(" · ")
                                append("${s.entriesDone}/${s.entriesTotal}")
                            }
                            s.currentEntryPath?.let {
                                if (it.isNotEmpty()) {
                                    if (isNotEmpty()) append("\n")
                                    append(it)
                                }
                            }
                        }
                    }
                }
                launch {
                    ObjectGraph.activeResult.collect { r ->
                        if (r == null) return@collect
                        isRunning = false
                        indeterminate = false
                        isCompleted = false
                        needsPassword = false
                        when (r) {
                            is ExtractResult.Completed -> {
                                isCompleted = true
                                indeterminate = false
                                percentValue = 100
                                detailText = "${r.entriesDone} · ${ErrorCatalog.formatBytes(r.bytesDone)}"
                                titleText = getString(R.string.progress_done)
                            }
                            is ExtractResult.Failed -> {
                                if (r.error.id == ErrorId.NEED_PASSWORD && srcPath.isNotEmpty()) {
                                    needsPassword = true
                                    titleText = getString(R.string.archive_encrypted)
                                    detailText = ""
                                } else {
                                    titleText = getString(R.string.progress_failed)
                                    detailText = r.error.message
                                }
                            }
                            else -> {
                                titleText = getString(R.string.progress_aborted)
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun ProgressDialogScreen() {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                ) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.MiddleEllipsis,
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = if (indeterminate && isRunning) "…" else "$percentValue%",
                        style = MaterialTheme.typography.displaySmallEmphasized,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(12.dp))
                    if (indeterminate && isRunning) {
                        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearWavyProgressIndicator(
                            progress = { (percentValue / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (detailText.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = detailText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.MiddleEllipsis,
                        )
                    }
                    if (needsPassword) {
                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(
                            value = passwordField,
                            onValueChange = { passwordField = it },
                            singleLine = true,
                            placeholder = { Text(stringResource(R.string.archive_password)) },
                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { finish() },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.progress_close))
                            }
                            Button(
                                onClick = ::retryWithPassword,
                                modifier = Modifier.weight(1.3f),
                            ) {
                                Text(stringResource(R.string.retry_password))
                            }
                        }
                    } else if (isRunning) {
                        Spacer(Modifier.height(18.dp))
                        FilledTonalButton(
                            onClick = {
                                ObjectGraph.activeJobId.value?.let { wid: UUID ->
                                    runCatching { WorkManager.getInstance(this@ProgressActivity).cancelWorkById(wid) }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 12.dp),
                        ) {
                            Text(stringResource(R.string.progress_cancel))
                        }
                    } else {
                        Spacer(Modifier.height(18.dp))
                        if (isCompleted && dstPath.isNotEmpty()) {
                            Button(
                                onClick = {
                                    startActivity(
                                        Intent(this@ProgressActivity, FileListActivity::class.java).apply {
                                            putExtra(FileListActivity.EXTRA_MODE, "browser")
                                            putExtra(FileListActivity.EXTRA_PATH, dstPath)
                                        },
                                    )
                                    finish()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(vertical = 12.dp),
                            ) {
                                Text(stringResource(R.string.progress_view))
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                        OutlinedButton(
                            onClick = { finish() },
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 12.dp),
                        ) {
                            Text(stringResource(R.string.progress_close))
                        }
                    }
                }
            }
        }
    }

    private fun retryWithPassword() {
        val pwd = passwordField.takeIf { it.isNotEmpty() }
        ObjectGraph.activeJobId.value?.let { wid: UUID ->
            runCatching { WorkManager.getInstance(this).cancelWorkById(wid) }
        }
        ObjectGraph.resetJobState()
        val req = OneTimeWorkRequestBuilder<ExtractionWorker>()
            .setInputData(
                workDataOf(
                    ExtractionWorker.KEY_SRC_PATH to srcPath,
                    ExtractionWorker.KEY_DST_PATH to dstPath,
                    ExtractionWorker.KEY_PASSWORD to pwd,
                ),
            )
            .build()
        WorkManager.getInstance(this).enqueue(req)
        needsPassword = false
        isCompleted = false
        isRunning = true
        indeterminate = true
        percentValue = 0
        titleText = getString(R.string.progress_title)
        detailText = ""
    }

    companion object {
        const val EXTRA_NAME = "name"
        const val EXTRA_SRC = "extra_src"
        const val EXTRA_DST = "extra_dst"
    }
}
