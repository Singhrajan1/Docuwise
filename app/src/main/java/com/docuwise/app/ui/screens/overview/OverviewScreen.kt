package com.docuwise.app.ui.screens.overview

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.docuwise.app.DocuWiseApp
import com.docuwise.app.data.model.DocumentCategory
import com.docuwise.app.data.model.DocumentEntity
import com.docuwise.app.service.ScanForegroundService
import com.docuwise.app.ui.theme.CategoryAcademics
import com.docuwise.app.ui.theme.CategoryBooks
import com.docuwise.app.ui.theme.CategoryFinance
import com.docuwise.app.ui.theme.CategoryGeneral
import com.docuwise.app.ui.theme.CategoryLegal
import com.docuwise.app.ui.theme.CategoryPersonal
import com.docuwise.app.ui.theme.EmeraldDark
import com.docuwise.app.ui.theme.EmeraldPrimary

import com.docuwise.app.data.local.DocumentDao

@Composable
fun OverviewScreen(
    documentDao: DocumentDao,
    onOpenQuickLook: (DocumentEntity) -> Unit,
    onMoveToBin: (DocumentEntity) -> Unit
) {
    val context = LocalContext.current

    val scanProgress by ScanForegroundService.scanProgress.collectAsState()
    val allDocuments by documentDao.getAllDocuments().collectAsState(initial = emptyList())
    val totalStorageBytes by documentDao.getTotalStorageBytes().collectAsState(initial = 0L)
    val reclaimableBytes by documentDao.getTotalReclaimableBytes().collectAsState(initial = 0L)

    var selectedCategory by remember { mutableStateOf<DocumentCategory?>(null) }

    val filteredDocuments = remember(allDocuments, selectedCategory) {
        if (selectedCategory == null) {
            allDocuments
        } else {
            allDocuments.filter { it.category == selectedCategory }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // App Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "DocuWise",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldDark
                )
                Text(
                    text = "Smart Document Hub",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }

            // Quick Scan Action Button
            Button(
                onClick = {
                    if (scanProgress.isRunning) {
                        ScanForegroundService.stopScan(context)
                    } else {
                        ScanForegroundService.startScan(context)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (scanProgress.isRunning) MaterialTheme.colorScheme.error else EmeraldDark
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = if (scanProgress.isRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (scanProgress.isRunning) "Stop" else "Scan Now",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
        }

        // Live Scanning Progress Banner
        AnimatedVisibility(visible = scanProgress.isRunning) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = EmeraldPrimary.copy(alpha = 0.12f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = scanProgress.statusMessage,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldDark
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = {
                            if (scanProgress.totalCount > 0) {
                                scanProgress.processedCount.toFloat() / scanProgress.totalCount.toFloat()
                            } else 0f
                        },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = EmeraldDark,
                        trackColor = EmeraldPrimary.copy(alpha = 0.2f)
                    )
                }
            }
        }

        // Storage Overview Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                StorageStatItem(
                    label = "Total PDFs",
                    value = allDocuments.size.toString(),
                    color = MaterialTheme.colorScheme.onSurface
                )
                StorageStatItem(
                    label = "Storage Used",
                    value = formatBytes(totalStorageBytes),
                    color = EmeraldDark
                )
                StorageStatItem(
                    label = "Recoverable",
                    value = formatBytes(reclaimableBytes),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        // Horizontal Category Filter Chips
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All (${allDocuments.size})", fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldDark.copy(alpha = 0.15f),
                        selectedLabelColor = EmeraldDark
                    )
                )
            }
            items(DocumentCategory.entries) { cat ->
                val count = allDocuments.count { it.category == cat }
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text("${cat.displayName} ($count)", fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = getCategoryColor(cat).copy(alpha = 0.15f),
                        selectedLabelColor = getCategoryColor(cat)
                    )
                )
            }
        }

        // Documents List
        if (filteredDocuments.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (allDocuments.isEmpty()) "Tap 'Scan Now' to index PDFs from storage." else "No documents found in this category.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredDocuments, key = { it.id }) { doc ->
                    DocumentCard(
                        doc = doc,
                        onOpen = { onOpenQuickLook(doc) },
                        onTrash = { onMoveToBin(doc) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageStatItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
    }
}

@Composable
private fun DocumentCard(
    doc: DocumentEntity,
    onOpen: () -> Unit,
    onTrash: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Format / Category Icon Box
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(getCategoryColor(doc.category).copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = null,
                    tint = getCategoryColor(doc.category),
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = doc.fileName,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryPill(category = doc.category)
                    if (doc.revisionCount > 1) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(EmeraldDark.copy(alpha = 0.15f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "v${doc.revisionCount}",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldDark
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${formatBytes(doc.fileSizeBytes)} • ${doc.pageCount}p",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }

            IconButton(
                onClick = onTrash,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Trash",
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun CategoryPill(category: DocumentCategory) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(getCategoryColor(category).copy(alpha = 0.15f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = category.displayName,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = getCategoryColor(category)
        )
    }
}

fun getCategoryColor(category: DocumentCategory): Color {
    return when (category) {
        DocumentCategory.FINANCE -> CategoryFinance
        DocumentCategory.LEGAL -> CategoryLegal
        DocumentCategory.ACADEMICS -> CategoryAcademics
        DocumentCategory.PERSONAL -> CategoryPersonal
        DocumentCategory.BOOKS -> CategoryBooks
        DocumentCategory.GENERAL -> CategoryGeneral
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.1f KB".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024) return "%.1f MB".format(mb)
    val gb = mb / 1024.0
    return "%.2f GB".format(gb)
}
