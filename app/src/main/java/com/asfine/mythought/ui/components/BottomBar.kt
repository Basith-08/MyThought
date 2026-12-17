package com.asfine.mythought.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.asfine.mythought.navigation.Screen

private data class NavigationItem(val route: String, val label: String, val icon: ImageVector)
private val navigationItems = listOf(
    NavigationItem(Screen.Dashboard.route, "Home", Icons.Outlined.Home),
    NavigationItem(Screen.Write.route, "Tulis", Icons.Outlined.EditNote),
    NavigationItem(Screen.History.route, "Riwayat", Icons.AutoMirrored.Outlined.MenuBook),
    NavigationItem(Screen.Profile.route, "Profil", Icons.Outlined.Person)
)

@Composable
fun BottomBar(currentRoute: String?, onNavigate: (String) -> Unit) {
    NavigationBar {
        navigationItems.forEach { item ->
            NavigationBarItem(
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = item.label },
                selected = currentRoute == item.route,
                onClick = { if (currentRoute != item.route) onNavigate(item.route) },
                icon = { Icon(item.icon, contentDescription = null) },
                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            )
        }
    }
}

/** Changes only navigation placement; the NavController and editor flush callbacks stay upstream. */
@Composable
fun AdaptiveNavigationScaffold(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    topBar: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        Row(Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight().verticalScroll(rememberScrollState()),
                    windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)
                ) {
                    navigationItems.forEach { item ->
                        NavigationRailItem(
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .semantics { contentDescription = item.label },
                            selected = currentRoute == item.route,
                            onClick = { if (currentRoute != item.route) onNavigate(item.route) },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }
            Scaffold(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                topBar = topBar,
                bottomBar = { if (!useRail) BottomBar(currentRoute, onNavigate) },
                content = content
            )
        }
    }
}
