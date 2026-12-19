package com.gharledger.app.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gharledger.app.data.TxType
import com.gharledger.app.ui.screens.CategoriesScreen
import com.gharledger.app.ui.screens.CloudSyncScreen
import com.gharledger.app.ui.screens.DetailScreen
import com.gharledger.app.ui.screens.EntryScreen
import com.gharledger.app.ui.screens.HistoryScreen
import com.gharledger.app.ui.screens.HomeScreen
import com.gharledger.app.ui.screens.ReceiptScreen
import com.gharledger.app.ui.screens.ReportsScreen
import com.gharledger.app.ui.screens.SettingsScreen

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Home", Icons.Rounded.Home),
    Tab("history", "History", Icons.Rounded.History),
    Tab("reports", "Reports", Icons.Rounded.Assessment),
    Tab("settings", "Settings", Icons.Rounded.Settings),
)

object Routes {
    fun entry(id: String? = null, type: String = TxType.EXPENSE) =
        if (id != null) "entry?id=$id&type=$type" else "entry?type=$type"
    fun detail(id: String) = "detail/$id"
    const val RECEIPT = "receipt"
    const val SYNC = "sync"
    const val CATEGORIES = "categories"
}

@Composable
fun GharApp(vm: AppViewModel) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = tabs.any { it.route == currentRoute }

    LaunchedEffect(Unit) {
        vm.messages.collect { snackbar.showSnackbar(it) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = { nav.switchTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(padding)) {
            composable("home") {
                HomeScreen(
                    vm = vm,
                    onAddExpense = { nav.navigate(Routes.entry(type = TxType.EXPENSE)) },
                    onAddPayment = { nav.navigate(Routes.entry(type = TxType.PAYMENT)) },
                    onScanReceipt = { nav.navigate(Routes.RECEIPT) },
                    onOpen = { nav.navigate(Routes.detail(it)) },
                    onSeeAll = { nav.switchTab("history") },
                    onOpenSync = { nav.navigate(Routes.SYNC) },
                )
            }
            composable("history") {
                HistoryScreen(vm = vm, onOpen = { nav.navigate(Routes.detail(it)) })
            }
            composable("reports") {
                ReportsScreen(vm = vm)
            }
            composable("settings") {
                SettingsScreen(
                    vm = vm,
                    onOpenSync = { nav.navigate(Routes.SYNC) },
                    onOpenCategories = { nav.navigate(Routes.CATEGORIES) },
                )
            }
            composable(
                "entry?id={id}&type={type}",
                arguments = listOf(
                    navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("type") { type = NavType.StringType; defaultValue = TxType.EXPENSE },
                ),
            ) { entry ->
                EntryScreen(
                    vm = vm,
                    editId = entry.arguments?.getString("id"),
                    initialType = entry.arguments?.getString("type") ?: TxType.EXPENSE,
                    onBack = { nav.popBackStack() },
                    onScanReceipt = { nav.navigate(Routes.RECEIPT) },
                )
            }
            composable("detail/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                val id = entry.arguments?.getString("id") ?: ""
                DetailScreen(
                    vm = vm,
                    id = id,
                    onBack = { nav.popBackStack() },
                    onEdit = { type -> nav.navigate(Routes.entry(id, type)) },
                )
            }
            composable(Routes.RECEIPT) {
                ReceiptScreen(vm = vm, onBack = { nav.popBackStack() }, onSaved = {
                    nav.popBackStack("home", inclusive = false)
                })
            }
            composable(Routes.SYNC) {
                CloudSyncScreen(vm = vm, onBack = { nav.popBackStack() })
            }
            composable(Routes.CATEGORIES) {
                CategoriesScreen(vm = vm, onBack = { nav.popBackStack() })
            }
        }
    }
}

private fun NavHostController.switchTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
