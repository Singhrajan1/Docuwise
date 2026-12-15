package com.docuwise.app.ui.screens.duplicates

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.docuwise.app.DocuWiseApp
import com.docuwise.app.data.model.DocumentEntity
import com.docuwise.app.data.model.DuplicateGroupEntity
import com.docuwise.app.data.model.DuplicateType
import androidx.compose.ui.graphics.Color
import com.docuwise.app.ui.screens.overview.formatBytes
import com.docuwise.app.ui.theme.EmeraldDark
import com.docuwise.app.ui.theme.EmeraldLight
import com.docuwise.app.ui.theme.EmeraldPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.docuwise.app.data.local.DocumentDao
import kotlinx.coroutines.withContext

@Composable
fun DuplicatesScreen(
    documentDao: DocumentDao,
    onOpenDiffViewer: (List<DocumentEntity>) -> Unit,
    onOpenQuickLook: (DocumentEntity) -> Unit,
    onMoveToBin: suspend (DocumentEntity) -> Unit
) {
    val scope = rememberCoroutineScope()

    var selectedTabIndex by remember { mutableStateOf(0) } // 0: Exact, 1: Similar
    var selectedPreset by remember { mutableStateOf("Near") } // Near, Strict, Loose

    // Auto-clean any pre-existing ghost clusters when entering the screen
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            documentDao.purgeGhostDuplicateGroups()
            documentDao.purgeOrphanDuplicateDocAssociations()
        }
    }

    val currentType = if (selectedTabIndex == 0) DuplicateType.EXACT else DuplicateType.SIMILAR
    val duplicateGroups by documentDao.getDuplicateGroups(currentType).collectAsState(initial = emptyList())
    val allDuplicateDocs by documentDao.getAllDuplicateDocuments().collectAsState(initial = emptyList())

    // Tracks documents selected for trashing
    val selectedDocIds = remember { mutableStateMapOf<Long, Boolean>() }

    // Reactive mapping of clusterId to active documents
    val groupDocsMap = remember(allDuplicateDocs) {
        allDuplicateDocs.groupBy { it.duplicateClusterId ?: "" }
    }

    // Filter to ONLY clusters that actually have 2 or more files indexed!
    // Ghost clusters (0 files) and solitary dissolved clusters (1 file) disappear immediately!
    val visibleGroups = remember(duplicateGroups, groupDocsMap, selectedTabIndex, selectedPreset) {
        duplicateGroups.filter { group ->
            val docs = groupDocsMap[group.clusterId]
            if (docs == null || docs.size < 2) {
                false
            } else if (selectedTabIndex == 1) {
                val minSimilarity = when (selectedPreset) {
                    "Strict" -> 95
                    "Near" -> 90
                    "Loose" -> 80
                    else -> 80
                }
                group.similarityPercentage >= minSimilarity
            } else {
                true
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Duplicates Review",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${visibleGroups.size} duplicate clusters detected",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }

            // Smart Auto-Select Button
            OutlinedButton(
                onClick = {
                    selectedDocIds.clear()
                    visibleGroups.forEach { group ->
                        val docs = groupDocsMap[group.clusterId] ?: emptyList()
                        val sorted = docs.sortedBy { it.lastModified }
                        // Keep oldest (original), mark newer copies for trashing
                        sorted.drop(1).forEach { doc ->
                            selectedDocIds[doc.id] = true
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Auto-Select", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Segmented Tabs: Exact vs Similar
        TabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = EmeraldLight
        ) {
            Tab(
                selected = selectedTabIndex == 0,
                onClick = { selectedTabIndex = 0 },
                text = { Text("Exact Matches (100%)", fontWeight = FontWeight.SemiBold) }
            )
            Tab(
                selected = selectedTabIndex == 1,
                onClick = { selectedTabIndex = 1 },
                text = { Text("Similar Files (Revisions)", fontWeight = FontWeight.SemiBold) }
            )
        }

        // Preset Chips for Similar Files
        if (selectedTabIndex == 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Strict (95%)", "Near (90%)", "Loose (80%)").forEach { preset ->
                    val key = preset.substringBefore(" ")
                    FilterChip(
                        selected = selectedPreset == key,
                        onClick = { selectedPreset = key },
                        label = { Text(preset, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldPrimary.copy(alpha = 0.25f),
                            selectedLabelColor = EmeraldLight
                        )
                    )
                }
            }
        }

        // Groups List
        if (visibleGroups.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No ${if (selectedTabIndex == 0) "exact duplicates" else "similar files"} found.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(visibleGroups, key = { it.clusterId }) { group ->
                    val docs = groupDocsMap[group.clusterId] ?: emptyList()
                    DuplicateGroupCard(
                        group = group,
                        documents = docs,
                        selectedDocIds = selectedDocIds,
                        onToggleDoc = { id ->
                            selectedDocIds[id] = !(selectedDocIds[id] ?: false)
                        },
                        onOpenCompare = { onOpenDiffViewer(docs) },
                        onOpenQuickLook = onOpenQuickLook,
                        onTrashDoc = { doc ->
                            selectedDocIds.remove(doc.id)
                            scope.launch {
                                onMoveToBin(doc)
                            }
                        }
                    )
                }
            }
        }

        // Batch Action Bar
        val selectedCount = selectedDocIds.count { it.value }
        if (selectedCount > 0) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$selectedCount files selected",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )

                    Button(
                        onClick = {
                            scope.launch {
                                val docsToTrash = visibleGroups.flatMap { group ->
                                    groupDocsMap[group.clusterId] ?: emptyList()
                                }.filter { selectedDocIds[it.id] == true }

                                selectedDocIds.clear()

                                docsToTrash.forEach { doc ->
                                    onMoveToBin(doc)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Move to Bin", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DuplicateGroupCard(
    group: DuplicateGroupEntity,
    documents: List<DocumentEntity>,
    selectedDocIds: Map<Long, Boolean>,
    onToggleDoc: (Long) -> Unit,
    onOpenCompare: () -> Unit,
    onOpenQuickLook: (DocumentEntity) -> Unit,
    onTrashDoc: (DocumentEntity) -> Unit
) {
    val reclaimableBytes = if (documents.size > 1) {
        val primaryId = group.primaryDocumentId
        val nonPrimary = documents.filter { it.id != primaryId }
        if (nonPrimary.isNotEmpty()) nonPrimary.sumOf { it.fileSizeBytes } else documents.drop(1).sumOf { it.fileSizeBytes }
    } else 0L

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, Color(0xFF27272A)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "${documents.size} copies • ${formatBytes(reclaimableBytes)} reclaimable",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = EmeraldLight
                    )
                    Text(
                        text = if (group.type == DuplicateType.EXACT) "Exact 100% SHA-256 match" else "${group.similarityPercentage}% text similarity",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }

                if (group.type == DuplicateType.SIMILAR && documents.size >= 2) {
                    OutlinedButton(
                        onClick = onOpenCompare,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Compare, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Compare", fontSize = 11.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(8.dp))

            // File items in group
            documents.forEachIndexed { index, doc ->
                val isSelected = selectedDocIds[doc.id] ?: false
                val isPrimary = doc.id == group.primaryDocumentId

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onOpenQuickLook(doc) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleDoc(doc.id) },
                        colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.error)
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = doc.fileName,
                                fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isPrimary) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(EmeraldPrimary.copy(alpha = 0.25f))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text("KEEP", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = EmeraldLight)
                                }
                            }
                        }
                        Text(
                            text = doc.parentFolder,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = formatBytes(doc.fileSizeBytes),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(
                        onClick = { onTrashDoc(doc) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Move to Bin",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
