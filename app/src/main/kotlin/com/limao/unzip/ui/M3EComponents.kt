@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.limao.unzip.ui

import android.graphics.Bitmap
import android.os.Environment
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.SubdirectoryArrowLeft
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.TonalToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.limao.unzip.R
import com.limao.unzip.files.ArchiveScanner
import com.limao.unzip.files.FileItems
import com.limao.unzip.files.Thumbs
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SheetAction(
    val label: String,
    val icon: ImageVector,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

data class FileVisualStyle(
    val icon: ImageVector,
    val containerColor: Color,
    val contentColor: Color,
)

@Composable
fun fileVisualStyle(name: String, isDir: Boolean): FileVisualStyle {
    val scheme = MaterialTheme.colorScheme
    if (isDir) {
        return FileVisualStyle(
            icon = Icons.Rounded.Folder,
            containerColor = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
        )
    }
    val lower = name.lowercase()
    return when {
        ArchiveScanner.isArchive(name) -> FileVisualStyle(
            Icons.Rounded.FolderZip,
            scheme.tertiaryContainer,
            scheme.onTertiaryContainer,
        )
        lower.endsWith(".apk") -> FileVisualStyle(
            Icons.Rounded.Android,
            scheme.secondaryContainer,
            scheme.onSecondaryContainer,
        )
        lower.endsWith(".pdf") -> FileVisualStyle(
            Icons.Rounded.PictureAsPdf,
            scheme.errorContainer,
            scheme.onErrorContainer,
        )
        lower.endsWith(".xls") || lower.endsWith(".xlsx") || lower.endsWith(".csv") -> FileVisualStyle(
            Icons.Rounded.TableChart,
            scheme.secondaryContainer,
            scheme.onSecondaryContainer,
        )
        lower.endsWith(".ppt") || lower.endsWith(".pptx") -> FileVisualStyle(
            Icons.Rounded.Slideshow,
            scheme.tertiaryContainer,
            scheme.onTertiaryContainer,
        )
        lower.endsWith(".doc") || lower.endsWith(".docx") || lower.endsWith(".txt") || lower.endsWith(".md") -> FileVisualStyle(
            Icons.Rounded.Description,
            scheme.primaryContainer,
            scheme.onPrimaryContainer,
        )
        FileItems.isTextName(name) -> FileVisualStyle(
            Icons.Rounded.Code,
            scheme.surfaceContainerHighest,
            scheme.onSurfaceVariant,
        )
        lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".mov") ||
            lower.endsWith(".avi") || lower.endsWith(".webm") || lower.endsWith(".3gp") -> FileVisualStyle(
            Icons.Rounded.VideoFile,
            scheme.primaryContainer,
            scheme.onPrimaryContainer,
        )
        FileItems.isAudioName(name) -> FileVisualStyle(
            Icons.Rounded.AudioFile,
            scheme.tertiaryContainer,
            scheme.onTertiaryContainer,
        )
        Thumbs.hasCover(name) -> FileVisualStyle(
            Icons.Rounded.Image,
            scheme.secondaryContainer,
            scheme.onSecondaryContainer,
        )
        else -> FileVisualStyle(
            Icons.AutoMirrored.Rounded.InsertDriveFile,
            scheme.surfaceContainerHighest,
            scheme.onSurfaceVariant,
        )
    }
}

@Composable
fun PolarisSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.primary,
        )
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun <T> PolarisConnectedButtonGroup(
    options: List<Pair<String, T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    icons: List<ImageVector?>? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, (label, value) ->
            val checked = value == selectedValue
            val shapes = when {
                options.size == 1 -> ToggleButtonDefaults.shapes()
                index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            TonalToggleButton(
                checked = checked,
                onCheckedChange = { if (it && value != selectedValue) onSelect(value) },
                shapes = shapes,
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.RadioButton },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
            ) {
                val icon = icons?.getOrNull(index)
                if (checked) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                } else if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun PolarisFileThumb(
    name: String,
    path: String?,
    isDir: Boolean,
    thumbKey: String? = null,
    selected: Boolean = false,
    size: Dp = 46.dp,
    cornerRadius: Dp = 14.dp,
) {
    val context = LocalContext.current
    val resolvedKey = thumbKey ?: path
    val shouldLoadCover = !isDir && resolvedKey != null && (thumbKey != null || Thumbs.hasCover(name))
    var bitmap by remember(resolvedKey, path, shouldLoadCover) {
        mutableStateOf<Bitmap?>(if (shouldLoadCover) Thumbs.cached(resolvedKey!!) else null)
    }

    LaunchedEffect(resolvedKey, path, shouldLoadCover) {
        if (shouldLoadCover && bitmap == null) {
            bitmap = Thumbs.load(context.applicationContext, resolvedKey!!, path)
        }
    }

    val style = fileVisualStyle(name, isDir)
    val targetShape: Shape = if (selected) {
        MaterialShapes.Cookie4Sided.toShape()
    } else {
        RoundedCornerShape(cornerRadius)
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(targetShape)
            .background(if (selected) MaterialTheme.colorScheme.primary else style.containerColor),
        contentAlignment = Alignment.Center,
    ) {
        val loadedBmp = bitmap
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(22.dp),
            )
        } else if (loadedBmp != null) {
            Image(
                bitmap = loadedBmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = style.icon,
                contentDescription = null,
                tint = style.contentColor,
                modifier = Modifier.size(if (size >= 52.dp) 26.dp else 22.dp),
            )
        }
    }
}

@Composable
fun PolarisLoadingState(
    label: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ContainedLoadingIndicator()
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun PolarisEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(MaterialShapes.SoftBurst.toShape())
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(36.dp),
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            action()
        }
    }
}

@Composable
fun PolarisActionSheet(
    title: String,
    subtitle: String? = null,
    actions: List<SheetAction>,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                itemsIndexed(actions) { index, action ->
                    val tint = if (action.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    val iconBg = if (action.destructive) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                    val iconFg = if (action.destructive) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    }
                    SegmentedListItem(
                        onClick = {
                            onDismiss()
                            action.onClick()
                        },
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = actions.size),
                        colors = ListItemDefaults.segmentedColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        ),
                        leadingContent = {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(iconBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = action.icon,
                                    contentDescription = null,
                                    tint = iconFg,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                        trailingContent = {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        content = {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = tint,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun PolarisFolderPickerSheet(
    title: String,
    confirmLabel: String,
    initialDir: File = Environment.getExternalStorageDirectory(),
    onPick: (File) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var currentDir by remember { mutableStateOf(initialDir) }
    val rootPath = remember { Environment.getExternalStorageDirectory().absolutePath }
    var subDirs by remember(currentDir) { mutableStateOf<List<File>>(emptyList()) }
    LaunchedEffect(currentDir) {
        subDirs = withContext(Dispatchers.IO) {
            runCatching {
                currentDir.listFiles { file -> file.isDirectory && !file.name.startsWith(".") }
                    ?.sortedBy { it.name.lowercase() }
            }.getOrNull() ?: emptyList()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = currentDir.absolutePath,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.StartEllipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            val canGoUp = currentDir.absolutePath != rootPath && currentDir.parentFile != null
            val totalCount = subDirs.size + if (canGoUp) 1 else 0
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 340.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                if (canGoUp) {
                    item(key = "..") {
                        SegmentedListItem(
                            onClick = { currentDir = currentDir.parentFile ?: currentDir },
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = totalCount),
                            colors = ListItemDefaults.segmentedColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            ),
                            leadingContent = {
                                Icon(
                                    imageVector = Icons.Rounded.SubdirectoryArrowLeft,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            content = {
                                Text(
                                    text = stringResource(R.string.pick_up),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            },
                        )
                    }
                }
                itemsIndexed(subDirs, key = { _, dir -> dir.absolutePath }) { idx, dir ->
                    val actualIndex = idx + if (canGoUp) 1 else 0
                    SegmentedListItem(
                        onClick = { currentDir = dir },
                        shapes = ListItemDefaults.segmentedShapes(index = actualIndex, count = totalCount),
                        colors = ListItemDefaults.segmentedColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        ),
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        trailingContent = {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        content = {
                            Text(
                                text = dir.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilledTonalButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.btn_cancel))
                }
                Button(
                    onClick = {
                        onPick(currentDir)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1.3f),
                ) {
                    Text(confirmLabel)
                }
            }
        }
    }
}

@Composable
fun PolarisInputDialog(
    title: String,
    initialValue: String,
    placeholder: String,
    confirmLabel: String = "OK",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }
    val trimmedValue = value.trim()
    val validName = trimmedValue.isNotEmpty() && trimmedValue != "." && trimmedValue != ".." &&
        trimmedValue.none { it == '/' || it == '\\' || it == '\u0000' }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
        },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                isError = value.isNotEmpty() && !validName,
                placeholder = { Text(placeholder) },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(trimmedValue) }, enabled = validName) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel))
            }
        },
    )
}

@Composable
fun PolarisConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            if (destructive) {
                Button(
                    onClick = onConfirm,
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(confirmLabel)
                }
            } else {
                Button(onClick = onConfirm) {
                    Text(confirmLabel)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel))
            }
        },
    )
}
