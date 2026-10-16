package com.docuwise.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.docuwise.app.data.local.DatabaseReindexer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.docuwise.app.data.bin.BinManager
import com.docuwise.app.data.model.BinItemEntity
import com.docuwise.app.data.model.DocumentEntity
import com.docuwise.app.navigation.Screen
import com.docuwise.app.navigation.WhatsAppBottomBar
import com.docuwise.app.ui.components.QuickLookContext
import com.docuwise.app.ui.components.QuickLookModal
import com.docuwise.app.ui.components.VerticalSplitDiffViewer
import com.docuwise.app.ui.screens.ai.AiAssistantScreen
import com.docuwise.app.ui.screens.bin.BinScreen
import com.docuwise.app.ui.screens.duplicates.DuplicatesScreen
import com.docuwise.app.ui.screens.overview.OverviewScreen
import com.docuwise.app.ui.screens.overview.formatBytes
import com.docuwise.app.ui.screens.permissions.PermissionRationaleScreen
import com.docuwise.app.ui.screens.permissions.isStoragePermissionGranted
import com.docuwise.app.ui.theme.DocuWiseTheme
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            DocuWiseTheme {
                DocuWiseMainContent()
            }
        }
    }
}

@Composable
fun DocuWiseMainContent() {
    val context = LocalContext.current
    var hasStoragePermission by remember { mutableStateOf(isStoragePermissionGranted()) }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Dynamically re-check storage permission on resume from Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasStoragePermission = isStoragePermissionGranted()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Check if a crash log was recorded previously
    var crashLogText by remember {
        mutableStateOf(
            try {
                val crashFile = File(context.filesDir, "last_crash.txt")
                if (crashFile.exists() && crashFile.length() > 0) crashFile.readText() else null
            } catch (_: Exception) {
                null
            }
        )
    }

    val clipboardManager = LocalClipboardManager.current

    if (crashLogText != null) {
        AlertDialog(
            onDismissRequest = { crashLogText = null },
            title = { Text("App Encountered an Issue", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = crashLogText ?: "",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 15.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(crashLogText ?: ""))
                        Toast.makeText(context, "Crash log copied to clipboard", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Copy Error")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        try {
                            File(context.filesDir, "last_crash.txt").delete()
                        } catch (_: Exception) {}
                        crashLogText = null
                    }
                ) {
                    Text("Dismiss & Continue")
                }
            }
        )
    }

    if (!hasStoragePermission) {
        PermissionRationaleScreen(
            onPermissionGranted = {
                hasStoragePermission = isStoragePermissionGranted()
            }
        )
    } else {
        DocuWiseAppScaffold()
    }
}

@Composable
fun DocuWiseAppScaffold() {
    val context = LocalContext.current.applicationContext
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Screen.Overview.route

    val database = remember { DocuWiseApp.getDatabase(context) }
    val documentDao = remember { database.documentDao() }
    val binDao = remember { database.binDao() }
    val feedbackDao = remember { database.searchFeedbackDao() }
    val scope = rememberCoroutineScope()

    val binManager = remember { BinManager(context, binDao, documentDao) }

    // Dynamic badge counters for WhatsApp Bottom Bar
    val duplicateCount by documentDao.getDuplicateGroupCount().collectAsState(initial = 0)
    val binCount by binDao.getBinItemCount().collectAsState(initial = 0)

    // QuickLook Modal Overlay State
    var quickLookTarget by remember { mutableStateOf<QuickLookTarget?>(null) }

    // Vertical Split Diff Viewer Overlay State
    var diffViewerDocs by remember { mutableStateOf<List<DocumentEntity>?>(null) }

    // Automatically reclassify existing files and enrich text snippets in background
    LaunchedEffect(Unit) {
        DatabaseReindexer.reclassifyAndEnrich(documentDao)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            bottomBar = {
                WhatsAppBottomBar(
                    currentRoute = currentRoute,
                    onNavigate = { route ->
                        if (route != currentRoute) {
                            navController.navigate(route) {
                                popUpTo(Screen.Overview.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                    duplicatesBadgeCount = duplicateCount,
                    binBadgeCount = binCount
                )
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Screen.Overview.route,
                modifier = Modifier.padding(innerPadding)
            ) {
                composable(Screen.Overview.route) {
                    OverviewScreen(
                        documentDao = documentDao,
                        onOpenQuickLook = { doc ->
                            quickLookTarget = QuickLookTarget.ActiveDoc(doc)
                        },
                        onMoveToBin = { doc ->
                            scope.launch { binManager.moveToBin(doc) }
                        }
                    )
                }

                composable(Screen.Duplicates.route) {
                    DuplicatesScreen(
                        documentDao = documentDao,
                        onOpenDiffViewer = { docs ->
                            diffViewerDocs = docs
                        },
                        onOpenQuickLook = { doc ->
                            quickLookTarget = QuickLookTarget.ActiveDoc(doc)
                        },
                        onMoveToBin = { doc ->
                            binManager.moveToBin(doc)
                        }
                    )
                }

                composable(Screen.Bin.route) {
                    BinScreen(
                        binDao = binDao,
                        binManager = binManager,
                        onOpenQuickLook = { binItem ->
                            quickLookTarget = QuickLookTarget.TrashedItem(binItem)
                        }
                    )
                }

                composable(Screen.AiAssistant.route) {
                    AiAssistantScreen(
                        documentDao = documentDao,
                        feedbackDao = feedbackDao,
                        onOpenQuickLook = { doc ->
                            quickLookTarget = QuickLookTarget.ActiveDoc(doc)
                        }
                    )
                }
            }
        }

        // Global macOS QuickLook Modal
        quickLookTarget?.let { target ->
            when (target) {
                is QuickLookTarget.ActiveDoc -> {
                    QuickLookModal(
                        filePath = target.doc.absolutePath,
                        fileName = target.doc.fileName,
                        fileSizeText = formatBytes(target.doc.fileSizeBytes),
                        contextType = QuickLookContext.DOCUMENT_LIST,
                        onDismiss = { quickLookTarget = null },
                        onContextAction = {
                            scope.launch { binManager.moveToBin(target.doc) }
                            quickLookTarget = null
                        }
                    )
                }
                is QuickLookTarget.TrashedItem -> {
                    QuickLookModal(
                        filePath = target.item.binAbsolutePath,
                        fileName = target.item.fileName,
                        fileSizeText = formatBytes(target.item.fileSizeBytes),
                        contextType = QuickLookContext.BIN,
                        onDismiss = { quickLookTarget = null },
                        onContextAction = {
                            scope.launch { binManager.restoreFromBin(target.item) }
                            quickLookTarget = null
                        }
                    )
                }
            }
        }

        // Global Vertical Split Difference Viewer
        diffViewerDocs?.let { docs ->
            VerticalSplitDiffViewer(
                documents = docs,
                onClose = { diffViewerDocs = null },
                onTrashDocument = { doc ->
                    scope.launch { binManager.moveToBin(doc) }
                    val remaining = diffViewerDocs?.filter { it.id != doc.id } ?: emptyList()
                    if (remaining.size < 2) {
                        diffViewerDocs = null
                    } else {
                        diffViewerDocs = remaining
                    }
                }
            )
        }
    }
}

sealed class QuickLookTarget {
    data class ActiveDoc(val doc: DocumentEntity) : QuickLookTarget()
    data class TrashedItem(val item: BinItemEntity) : QuickLookTarget()
}
