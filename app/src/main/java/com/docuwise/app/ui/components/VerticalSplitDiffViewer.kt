package com.docuwise.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Difference
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.docuwise.app.data.model.DocumentEntity
import com.docuwise.app.similarity.DiffChunk
import com.docuwise.app.similarity.DiffType
import com.docuwise.app.similarity.MinHashEngine
import com.docuwise.app.ui.screens.overview.formatBytes
import com.docuwise.app.ui.theme.DiffAddedGreen
import com.docuwise.app.ui.theme.DiffAddedGreenText
import com.docuwise.app.ui.theme.DiffRemovedRed
import com.docuwise.app.ui.theme.DiffRemovedRedText
import com.docuwise.app.ui.theme.EmeraldDark
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerticalSplitDiffViewer(
    documents: List<DocumentEntity>,
    onClose: () -> Unit,
    onTrashDocument: (DocumentEntity) -> Unit
) {
    if (documents.size < 2) {
        onClose()
        return
    }

    var topDocIndex by remember { mutableIntStateOf(0) }
    var bottomDocIndex by remember { mutableIntStateOf(1.coerceAtMost(documents.size - 1)) }
    var isSyncLocked by remember { mutableStateOf(true) }
    var showTextDiffSheet by remember { mutableStateOf(false) }

    val topDoc = documents.getOrNull(topDocIndex) ?: documents[0]
    val bottomDoc = documents.getOrNull(bottomDocIndex) ?: documents[1]

    val minHashEngine = remember { MinHashEngine() }
    val (topDiffs, bottomDiffs) = remember(topDoc.id, bottomDoc.id) {
        minHashEngine.computeSentenceDiff(
            topDoc.extractedTextSnippet ?: "No text content available.",
            bottomDoc.extractedTextSnippet ?: "No text content available."
        )
    }

    val topListState = rememberLazyListState()
    val bottomListState = rememberLazyListState()

    // Bidirectional synchronized scrolling with active-drag protection
    LaunchedEffect(isSyncLocked) {
        if (!isSyncLocked) return@LaunchedEffect
        snapshotFlow { topListState.firstVisibleItemIndex to topListState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .collect { (index, offset) ->
                if (topListState.isScrollInProgress) {
                    bottomListState.scrollToItem(index, offset)
                }
            }
    }

    LaunchedEffect(isSyncLocked) {
        if (!isSyncLocked) return@LaunchedEffect
        snapshotFlow { bottomListState.firstVisibleItemIndex to bottomListState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .collect { (index, offset) ->
                if (bottomListState.isScrollInProgress) {
                    topListState.scrollToItem(index, offset)
                }
            }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Ultra-Compact Top Bar (Combined Header & Upper Doc Info) ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Close Button
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Upper Document Label & Meta
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(EmeraldDark.copy(alpha = 0.15f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text("UPPER", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = EmeraldDark)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = topDoc.fileName,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${formatBytes(topDoc.fileSizeBytes)} • ${topDoc.pageCount} pgs",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }

                // Primary Prominent Sync Lock Pill (ALWAYS ON-SCREEN & VISIBLE)
                Surface(
                    onClick = { isSyncLocked = !isSyncLocked },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSyncLocked) EmeraldDark else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (isSyncLocked) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isSyncLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isSyncLocked) "Sync On" else "Sync Off",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Text Diffs Sheet Button
                IconButton(
                    onClick = { showTextDiffSheet = true },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Difference,
                        contentDescription = "Text Diffs",
                        modifier = Modifier.size(18.dp),
                        tint = EmeraldDark
                    )
                }

                // Trash Upper Document
                IconButton(
                    onClick = { onTrashDocument(topDoc) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Trash Upper",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Document Switcher for clusters of 3+ files (compact horizontal scroll)
            if (documents.size > 2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Upper: ", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(documents.size) { idx ->
                            val doc = documents[idx]
                            FilterChip(
                                selected = topDocIndex == idx,
                                onClick = { topDocIndex = idx },
                                label = { Text(doc.fileName.take(10), fontSize = 10.sp) },
                                modifier = Modifier.height(26.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)

            // ── Upper Document Display Pane (Maximized Screen Area) ──
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                PdfDocumentView(
                    filePath = topDoc.absolutePath,
                    modifier = Modifier.fillMaxSize(),
                    listState = topListState,
                    showPageNumberBadge = true,
                    backgroundColor = Color(0xFF1E2428)
                )
            }

            // ── Middle Divider Bar (Lower Doc Info + Interactive Sync Pill) ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF3B82F6).copy(alpha = 0.15f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text("LOWER", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF3B82F6))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bottomDoc.fileName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatBytes(bottomDoc.fileSizeBytes)} • ${bottomDoc.pageCount} pgs",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }

                // Center tactile sync indicator / toggle
                Surface(
                    onClick = { isSyncLocked = !isSyncLocked },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSyncLocked) EmeraldDark.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant,
                    border = if (!isSyncLocked) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isSyncLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(11.dp),
                            tint = if (isSyncLocked) EmeraldDark else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (isSyncLocked) "SYNCED" else "INDEPENDENT",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSyncLocked) EmeraldDark else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Trash Lower Document
                IconButton(
                    onClick = { onTrashDocument(bottomDoc) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Trash Lower",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            // Document Switcher for Lower Pane (clusters of 3+ files)
            if (documents.size > 2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Lower: ", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(documents.size) { idx ->
                            val doc = documents[idx]
                            FilterChip(
                                selected = bottomDocIndex == idx,
                                onClick = { bottomDocIndex = idx },
                                label = { Text(doc.fileName.take(10), fontSize = 10.sp) },
                                modifier = Modifier.height(26.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)

            // ── Lower Document Display Pane (Maximized Screen Area) ──
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                PdfDocumentView(
                    filePath = bottomDoc.absolutePath,
                    modifier = Modifier.fillMaxSize(),
                    listState = bottomListState,
                    showPageNumberBadge = true,
                    backgroundColor = Color(0xFF1E2428)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)

            // ── Bottom Action Bar (Compact) ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onTrashDocument(topDoc)
                        onClose()
                    },
                    modifier = Modifier.weight(1f).height(38.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Trash Upper", fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick = {
                        onTrashDocument(bottomDoc)
                        onClose()
                    },
                    modifier = Modifier.weight(1f).height(38.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Trash Lower", fontSize = 11.sp)
                }

                Button(
                    onClick = onClose,
                    modifier = Modifier.weight(1f).height(38.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldDark),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Keep Both", fontSize = 11.sp)
                }
            }
        }
    }

    // Modal Bottom Sheet for inspecting textual diffs
    if (showTextDiffSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTextDiffSheet = false },
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.75f)
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Text Differences Analysis",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                        Text(
                            text = "Sentence-level variations extracted from both files",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }

                    IconButton(onClick = { showTextDiffSheet = false }) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                var selectedDiffTab by remember { mutableIntStateOf(0) }
                TabRow(
                    selectedTabIndex = selectedDiffTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = EmeraldDark
                ) {
                    Tab(
                        selected = selectedDiffTab == 0,
                        onClick = { selectedDiffTab = 0 },
                        text = { Text("Upper Diffs (${topDiffs.size})", fontSize = 12.sp) }
                    )
                    Tab(
                        selected = selectedDiffTab == 1,
                        onClick = { selectedDiffTab = 1 },
                        text = { Text("Lower Diffs (${bottomDiffs.size})", fontSize = 12.sp) }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                val displayedChunks = if (selectedDiffTab == 0) topDiffs else bottomDiffs
                DiffTextList(chunks = displayedChunks)
            }
        }
    }
}

@Composable
private fun DiffTextList(chunks: List<DiffChunk>) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(chunks) { chunk ->
            val bgColor = when (chunk.type) {
                DiffType.ADDED -> DiffAddedGreen
                DiffType.REMOVED -> DiffRemovedRed
                DiffType.SAME -> Color.Transparent
            }
            val textColor = when (chunk.type) {
                DiffType.ADDED -> DiffAddedGreenText
                DiffType.REMOVED -> DiffRemovedRedText
                DiffType.SAME -> MaterialTheme.colorScheme.onSurface
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(bgColor)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = chunk.text,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = textColor
                )
            }
        }
    }
}
