package com.jagica.bookshelf

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jagica.bookshelf.scan.ScanScreen
import com.jagica.bookshelf.ui.AppTheme
import com.jagica.bookshelf.ui.BackupScreen
import com.jagica.bookshelf.ui.ItemDetailScreen
import com.jagica.bookshelf.ui.ItemEditScreen
import com.jagica.bookshelf.ui.ItemsScreen
import com.jagica.bookshelf.ui.MainViewModel
import com.jagica.bookshelf.ui.ShelfScreen
import com.jagica.bookshelf.ui.ShelvesScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { AppTheme { AppNav() } }
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("items", Kind.Many, Kind.icon),
    Tab("shelves", "${Kind.SHELF}s", Icons.Filled.GridView),
    Tab("backup", "Backup", Icons.Filled.Backup),
)

@Composable
private fun AppNav() {
    val nav = rememberNavController()
    val vm: MainViewModel = viewModel()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showTabs = tabs.any { it.route == route }

    Scaffold(
        bottomBar = {
            if (showTabs) NavigationBar {
                tabs.forEach { t ->
                    NavigationBarItem(
                        selected = route == t.route,
                        onClick = { nav.switchTab(t.route) },
                        icon = { Icon(t.icon, null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { inner ->
        // Only the bottom inset here; each screen's top bar handles the status bar.
        NavHost(nav, startDestination = "items", modifier = Modifier.padding(bottom = inner.calculateBottomPadding())) {
            composable("items") {
                ItemsScreen(
                    vm,
                    openItem = { nav.navigate("item/$it") },
                    addItem = { nav.navigate("edit/0") },
                    scan = { nav.navigate("scan") },
                )
            }
            composable("shelves") {
                ShelvesScreen(vm, openShelf = { nav.navigate("shelf/$it") }, openItem = { nav.navigate("item/$it") })
            }
            composable("backup") { BackupScreen(vm) }

            composable("scan") {
                ScanScreen(
                    vm,
                    onBack = { nav.popBackStack() },
                    onScanned = { nav.navigate("edit/0") { popUpTo("scan") { inclusive = true } } },
                    onExisting = { id -> nav.navigate("item/$id") { popUpTo("scan") { inclusive = true } } },
                )
            }
            composable("edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                val id = e.arguments?.getLong("id") ?: 0L
                ItemEditScreen(vm, id, onBack = { nav.popBackStack() }, onSaved = { savedId ->
                    if (id == 0L) nav.navigate("item/$savedId") { popUpTo("edit/{id}") { inclusive = true } }
                    else nav.popBackStack()
                })
            }
            composable("item/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                val id = e.arguments?.getLong("id") ?: 0L
                ItemDetailScreen(
                    vm, id,
                    onBack = { nav.popBackStack() },
                    onEdit = { nav.navigate("edit/$id") },
                    onPlace = { itemId, shelfId -> nav.navigate("shelf/$shelfId?place=$itemId") },
                )
            }
            composable(
                "shelf/{id}?place={place}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("place") { type = NavType.LongType; defaultValue = -1L },
                ),
            ) { e ->
                val id = e.arguments?.getLong("id") ?: 0L
                val place = e.arguments?.getLong("place")?.takeIf { it > 0 }
                ShelfScreen(vm, id, place, onBack = { nav.popBackStack() }, openItem = { nav.navigate("item/$it") })
            }
        }
    }
}

private fun NavHostController.switchTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
