package com.docuwise.app.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(
    val route: String,
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Overview : Screen(
        route = "overview",
        title = "Overview",
        selectedIcon = Icons.Filled.Folder,
        unselectedIcon = Icons.Outlined.Folder
    )

    data object Duplicates : Screen(
        route = "duplicates",
        title = "Duplicates",
        selectedIcon = Icons.Filled.ContentCopy,
        unselectedIcon = Icons.Outlined.ContentCopy
    )

    data object Bin : Screen(
        route = "bin",
        title = "Bin",
        selectedIcon = Icons.Filled.Delete,
        unselectedIcon = Icons.Outlined.Delete
    )

    data object AiAssistant : Screen(
        route = "ai_assistant",
        title = "AI Hub",
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome
    )

    companion object {
        val bottomNavItems: List<Screen>
            get() = listOf(Overview, Duplicates, Bin, AiAssistant)
    }
}
