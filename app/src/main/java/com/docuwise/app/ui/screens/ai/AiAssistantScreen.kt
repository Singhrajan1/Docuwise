package com.docuwise.app.ui.screens.ai

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.docuwise.app.ai.EnglishStemmer
import com.docuwise.app.ai.SemanticSearchEngine
import com.docuwise.app.ai.SemanticSearchResult
import com.docuwise.app.ai.TfIdfIndex
import com.docuwise.app.data.local.DocumentDao
import com.docuwise.app.data.local.SearchFeedbackDao
import com.docuwise.app.data.model.DocumentEntity
import com.docuwise.app.data.model.SearchFeedbackEntity
import com.docuwise.app.ui.components.AiSummaryModal
import com.docuwise.app.ui.components.RevisionHistoryModal
import com.docuwise.app.ui.screens.overview.formatBytes
import com.docuwise.app.ui.screens.overview.getCategoryColor
import androidx.compose.foundation.BorderStroke
import com.docuwise.app.ui.theme.EmeraldDark
import com.docuwise.app.ui.theme.EmeraldLight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiAssistantScreen(
    documentDao: DocumentDao,
    feedbackDao: SearchFeedbackDao,
    onOpenQuickLook: (DocumentEntity) -> Unit
) {
    val allDocuments by documentDao.getAllDocuments().collectAsState(initial = emptyList())
    val searchEngine = remember { SemanticSearchEngine() }
    val tfIdfIndex = remember { TfIdfIndex() }
    val coroutineScope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilterPreset by remember { mutableStateOf<String?>(null) }
    var documentForSummary by remember { mutableStateOf<DocumentEntity?>(null) }
    var documentForRevisions by remember { mutableStateOf<DocumentEntity?>(null) }

    // In-session set of doc IDs user marked as Not Relevant (optimistic UI hide)
    var locallyExcludedIds by remember { mutableStateOf(setOf<Long>()) }

    // Rebuild TF-IDF index whenever documents change (background thread)
    LaunchedEffect(allDocuments) {
        if (allDocuments.isNotEmpty()) {
            withContext(Dispatchers.Default) {
                tfIdfIndex.build(allDocuments)
            }
        }
    }

    // Execute semantic search or filter
    val searchResults: List<SemanticSearchResult> = remember(
        allDocuments, searchQuery, selectedFilterPreset, locallyExcludedIds
    ) {
        when {
            selectedFilterPreset == "Edited Revisions" -> {
                allDocuments
                    .filter { it.revisionCount > 1 && it.id !in locallyExcludedIds }
                    .map { doc ->
                        SemanticSearchResult(
                            document = doc,
                            relevanceScore = 100,
                            matchedConcepts = listOf("Revision v${doc.revisionCount}"),
                            highlightedSnippet = doc.extractedTextSnippet?.take(150)
                                ?: "Document modified on disk."
                        )
                    }
            }
            searchQuery.isNotBlank() -> {
                searchEngine.search(
                    query = searchQuery,
                    documents = allDocuments,
                    tfIdfIndex = if (tfIdfIndex.isReady()) tfIdfIndex else null,
                    excludedDocIds = locallyExcludedIds
                )
            }
            else -> emptyList()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(EmeraldDark.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = EmeraldDark,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "AI Document Assistant",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "100% Offline semantic search & extractive summaries",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }
        }

        // Natural Language Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = {
                searchQuery = it
                if (it.isNotBlank()) selectedFilterPreset = null
            },
            placeholder = { Text("Search topics, e.g. 'tax return', 'ticket', 'invoice'...", fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = EmeraldDark) },
            trailingIcon = {
                if (searchQuery.isNotEmpty() || selectedFilterPreset != null) {
                    IconButton(onClick = {
                        searchQuery = ""
                        selectedFilterPreset = null
                    }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = EmeraldLight,
                unfocusedBorderColor = Color(0xFF27272A),
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )

        // Topic Filter Chips
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val presets = listOf(
                "Tax & Invoices",
                "Contracts & Legal",
                "Medical & Health",
                "Academic Notes",
                "IDs & Personal",
                "Edited Revisions"
            )

            presets.forEach { preset ->
                item {
                    val isSelected = selectedFilterPreset == preset || (searchQuery.isNotBlank() && preset.lowercase().contains(searchQuery.lowercase()))
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            if (selectedFilterPreset == preset) {
                                selectedFilterPreset = null
                                searchQuery = ""
                            } else {
                                selectedFilterPreset = preset
                                searchQuery = if (preset == "Edited Revisions") "" else preset.split("&", " ").first().lowercase()
                            }
                        },
                        label = {
                            Text(
                                text = preset,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldDark.copy(alpha = 0.15f),
                            selectedLabelColor = EmeraldDark
                        )
                    )
                }
            }
        }

        // Content Area
        if (searchQuery.isBlank() && selectedFilterPreset == null) {
            // Default Welcome & Topic Suggestions
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = EmeraldDark.copy(alpha = 0.5f),
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Instant Offline Semantic Discovery",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Type any natural topic or choose a preset above. DocuWise semantically retrieves related documents, generates instant summaries, and tracks file revisions on your device.",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "💡 Long-press any result to mark it as not relevant",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else if (searchResults.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No documents found matching '$searchQuery'.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        } else {
            // Results List
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        text = "${searchResults.size} relevant document${if (searchResults.size > 1) "s" else ""} found",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                items(searchResults, key = { it.document.id }) { result ->
                    SearchResultCard(
                        result = result,
                        onOpen = { onOpenQuickLook(result.document) },
                        onSummarize = { documentForSummary = result.document },
                        onViewRevisions = { documentForRevisions = result.document },
                        onMarkNotRelevant = {
                            // Optimistically hide immediately
                            locallyExcludedIds = locallyExcludedIds + result.document.id
                            // Persist to DB in background
                            coroutineScope.launch {
                                val normalizedQuery = searchQuery.lowercase().trim()
                                    .split("[^a-zA-Z0-9]+".toRegex())
                                    .filter { it.length >= 2 }
                                    .map { EnglishStemmer.stem(it) }
                                    .joinToString(" ")
                                feedbackDao.insertFeedback(
                                    SearchFeedbackEntity(
                                        queryNormalized = normalizedQuery,
                                        documentId = result.document.id,
                                        feedbackType = "NOT_RELEVANT"
                                    )
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    // AI Summary Modal
    documentForSummary?.let { doc ->
        AiSummaryModal(
            document = doc,
            onDismiss = { documentForSummary = null },
            onOpenQuickLook = { onOpenQuickLook(doc) },
            onOpenRevisions = if (doc.revisionCount > 1) {
                { documentForRevisions = doc }
            } else null
        )
    }

    // Revision History Modal
    documentForRevisions?.let { doc ->
        RevisionHistoryModal(
            document = doc,
            documentDao = documentDao,
            onDismiss = { documentForRevisions = null },
            onOpenQuickLook = { onOpenQuickLook(doc) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun SearchResultCard(
    result: SemanticSearchResult,
    onOpen: () -> Unit,
    onSummarize: () -> Unit,
    onViewRevisions: () -> Unit,
    onMarkNotRelevant: () -> Unit
) {
    val doc = result.document
    var showFeedbackDialog by remember { mutableStateOf(false) }

    // Long-press "Not Relevant" confirmation dialog
    if (showFeedbackDialog) {
        AlertDialog(
            onDismissRequest = { showFeedbackDialog = false },
            icon = { Icon(Icons.Default.ThumbDown, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Mark as Not Relevant?", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    text = "\"${doc.fileName}\" will be hidden from results for this search. This helps DocuWise learn your preferences.",
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showFeedbackDialog = false
                    onMarkNotRelevant()
                }) {
                    Text("Hide It", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showFeedbackDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = {},
                onLongClick = { showFeedbackDialog = true }
            ),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, Color(0xFF27272A)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            // Top Row: Category Icon, Filename & Relevance Score
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(getCategoryColor(doc.category).copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = getCategoryColor(doc.category),
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = doc.fileName,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        // Revision Badge if modified
                        if (doc.revisionCount > 1) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                onClick = onViewRevisions,
                                shape = RoundedCornerShape(4.dp),
                                color = EmeraldDark.copy(alpha = 0.12f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(10.dp), tint = EmeraldDark)
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = "v${doc.revisionCount}",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldDark
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "${formatBytes(doc.fileSizeBytes)} • ${doc.pageCount} pgs • ${doc.category.displayName}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }

                // Relevance Score Badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(EmeraldDark.copy(alpha = 0.12f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${result.relevanceScore}%",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldDark
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Semantic Snippet
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    .padding(8.dp)
            ) {
                Text(
                    text = result.highlightedSnippet,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Matched Concept Tags & Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    result.matchedConcepts.take(3).forEach { concept ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(text = concept, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onSummarize,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Summary", fontSize = 10.sp)
                    }

                    OutlinedButton(
                        onClick = onOpen,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Preview", fontSize = 10.sp)
                    }
                }
            }
        }
    }
}
