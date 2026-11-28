package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.catalog.EmbeddedCodeCatalog
import com.example.data.catalog.EmbeddedCodeFileEntry
import com.example.data.catalog.EmbeddedCodeInventory
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.SovereignGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun EmbeddedCodeExplorerDialog(
    inventory: EmbeddedCodeInventory,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedFile by remember { mutableStateOf<EmbeddedCodeFileEntry?>(null) }
    var loadedFileContent by remember { mutableStateOf("") }
    var loadedFileSha256 by remember { mutableStateOf("") }

    val categories = remember(inventory.files) {
        listOf("All") + inventory.files.map { it.category }.distinct().sorted()
    }

    val filteredFiles = remember(inventory.files, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        inventory.files.filter { file ->
            val catOk = selectedCategory == "All" || file.category == selectedCategory
            val queryOk = q.isBlank() ||
                file.path.lowercase().contains(q) ||
                file.category.lowercase().contains(q)
            catOk && queryOk
        }
    }

    LaunchedEffect(selectedFile) {
        val target = selectedFile ?: return@LaunchedEffect
        loadedFileContent = "Loading ${target.path} from APK assets..."
        loadedFileSha256 = ""
        val (content, actualSha) = withContext(Dispatchers.IO) {
            EmbeddedCodeCatalog.readSourceFile(context, target)
        }
        loadedFileContent = content
        loadedFileSha256 = actualSha
    }

    Dialog(
        onDismissRequest = {
            if (selectedFile != null) {
                selectedFile = null
            } else {
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .testTag("embedded_code_explorer_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, EmeraldShield.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (selectedFile != null) {
                            IconButton(
                                onClick = { selectedFile = null },
                                modifier = Modifier.testTag("code_explorer_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to file list",
                                    tint = EmeraldShield
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Default.Code,
                                contentDescription = null,
                                tint = EmeraldShield
                            )
                        }
                        Column {
                            Text(
                                text = selectedFile?.fileName ?: "All Code Files in APK (${inventory.totalFiles})",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = selectedFile?.path
                                    ?: "${inventory.totalFiles} files • ${(inventory.totalBytes / 1024L)} KB • 2.5 GB (${inventory.vaultCapacityMb} MB) Download Store",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("code_explorer_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close explorer",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val activeFile = selectedFile
                if (activeFile != null) {
                    val shaMatches = loadedFileSha256.isNotBlank() &&
                        loadedFileSha256.equals(activeFile.sha256, ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = (if (shaMatches) EmeraldShield else SovereignGold).copy(alpha = 0.12f),
                        border = BorderStroke(
                            1.dp,
                            (if (shaMatches) EmeraldShield else SovereignGold).copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = null,
                                tint = if (shaMatches) EmeraldShield else SovereignGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = if (shaMatches) {
                                        "SHA-256 Verified (${activeFile.sizeBytes} bytes)"
                                    } else {
                                        "Size: ${activeFile.sizeBytes} bytes • Category: ${activeFile.category}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (shaMatches) EmeraldShield else SovereignGold
                                )
                                Text(
                                    text = loadedFileSha256.ifBlank { activeFile.sha256 },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        Text(
                            text = loadedFileContent,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                                .padding(14.dp)
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Search, contentDescription = null)
                        },
                        placeholder = { Text("Search Kotlin, Swift, XML, Gradle, Test, or Doc path...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("code_explorer_search_input")
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categories) { category ->
                            val selected = selectedCategory == category
                            FilterChip(
                                selected = selected,
                                onClick = { selectedCategory = category },
                                label = { Text(category) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldShield.copy(alpha = 0.2f),
                                    selectedLabelColor = EmeraldShield
                                )
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredFiles, key = { it.path }) { entry ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedFile = entry }
                                    .testTag("code_file_item_${entry.fileName}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = entry.fileName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = entry.path,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${entry.category} • ${entry.sizeBytes} B • ${entry.sha256.take(12)}...",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (entry.category == "iOS Swift") SovereignGold else EmeraldShield
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Default.Code,
                                        contentDescription = "Open file",
                                        tint = EmeraldShield,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        if (filteredFiles.isEmpty()) {
                            item {
                                Text(
                                    text = "No embedded APK files matched \"$searchQuery\".",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrimsonLock,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                }
            }
        }
    }
}
