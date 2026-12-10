package com.linkbox.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.linkbox.LinkBoxApplication
import com.linkbox.ui.batch.BatchScreen
import com.linkbox.ui.category.CategoryDetailScreen
import com.linkbox.ui.category.CategoryScreen
import com.linkbox.ui.common.AppViewModel
import com.linkbox.ui.common.containerViewModel
import com.linkbox.ui.common.showLinkMessage
import com.linkbox.ui.components.ClipboardSuggestionBar
import com.linkbox.ui.detail.DetailScreen
import com.linkbox.ui.editor.EditorScreen
import com.linkbox.ui.favorite.FavoriteScreen
import com.linkbox.ui.home.HomeScreen
import com.linkbox.ui.reader.ReaderScreen
import com.linkbox.ui.rules.CategoryRulesScreen
import com.linkbox.ui.search.SearchScreen
import com.linkbox.ui.settings.SettingsScreen
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val CATEGORIES = "categories"
    const val FAVORITES = "favorites"
    const val SETTINGS = "settings"
    const val SEARCH = "search"
    const val DETAIL = "detail/{linkId}"
    const val EDITOR = "editor?linkId={linkId}"
    const val CATEGORY_DETAIL = "category/{categoryId}?name={name}"
    const val BATCH = "batch?preselectId={preselectId}"
    const val READER = "reader/{linkId}"
    const val RULES = "rules"

    fun detail(id: Long) = "detail/$id"
    fun editor(id: Long? = null) = if (id == null) "editor" else "editor?linkId=$id"
    fun categoryDetail(id: Long, name: String) = "category/$id?name=${Uri.encode(name)}"
    fun batch(preselectId: Long? = null) = if (preselectId == null) "batch" else "batch?preselectId=$preselectId"
    fun reader(linkId: Long) = "reader/$linkId"
}

private data class TabItem(val route: String, val label: String, val selected: ImageVector, val unselected: ImageVector)

private val TABS = listOf(
    TabItem(Routes.HOME, "收件箱", Icons.Filled.Inbox, Icons.Outlined.Inbox),
    TabItem(Routes.CATEGORIES, "分类", Icons.Filled.GridView, Icons.Outlined.GridView),
    TabItem(Routes.FAVORITES, "收藏", Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder),
    TabItem(Routes.SETTINGS, "设置", Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun LinkBoxApp() {
    val context = LocalContext.current
    val application = context.applicationContext as LinkBoxApplication
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val appViewModel: AppViewModel = containerViewModel { AppViewModel(it) }
    val pendingShare by application.pendingShare.collectAsStateWithLifecycle()
    val clipboardSuggestion by appViewModel.clipboardSuggestion.collectAsStateWithLifecycle()

    // 系统分享：无论用户当前在哪个页面，都先保存再提示。
    LaunchedEffect(pendingShare) {
        val payload = pendingShare ?: return@LaunchedEffect
        application.consumeShare()
        appViewModel.importShare(payload)
        navController.navigate(Routes.HOME) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
        }
    }

    LaunchedEffect(Unit) {
        appViewModel.messages.collect { message ->
            snackbarHostState.showLinkMessage(message)
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = TABS.any { it.route == currentRoute }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    TABS.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navController.navigateToTab(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selected else tab.unselected,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onSurface,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                indicatorColor = MaterialTheme.colorScheme.surfaceVariant,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            val suggestion = clipboardSuggestion
            if (suggestion != null && !suggestion.autoSave) {
                ClipboardSuggestionBar(
                    suggestion = suggestion,
                    onSave = { appViewModel.acceptClipboardSuggestion() },
                    onDismiss = { appViewModel.dismissClipboardSuggestion() }
                )
            }
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.weight(1f)
            ) {
            composable(Routes.HOME) {
                HomeScreen(
                    onOpenDetail = { navController.navigate(Routes.detail(it)) },
                    onOpenSearch = { navController.navigate(Routes.SEARCH) },
                    onAddLink = { navController.navigate(Routes.editor()) },
                    onOpenFavorites = { navController.navigateToTab(Routes.FAVORITES) },
                    onOpenReadLater = { navController.navigateToTab(Routes.FAVORITES) },
                    onOpenBatch = { navController.navigate(Routes.batch()) },
                    onLongPressLink = { navController.navigate(Routes.batch(it)) }
                )
            }
            composable(Routes.CATEGORIES) {
                CategoryScreen(
                    onOpenCategory = { id, name -> navController.navigate(Routes.categoryDetail(id, name)) }
                )
            }
            composable(Routes.FAVORITES) {
                FavoriteScreen(
                    onOpenDetail = { navController.navigate(Routes.detail(it)) },
                    onAddLink = { navController.navigate(Routes.editor()) }
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(onOpenRules = { navController.navigate(Routes.RULES) })
            }
            composable(Routes.SEARCH) {
                SearchScreen(
                    onBack = { navController.popBackStack() },
                    onOpenDetail = { navController.navigate(Routes.detail(it)) }
                )
            }
            composable(
                route = Routes.DETAIL,
                arguments = listOf(navArgument("linkId") { type = NavType.LongType })
            ) { entry ->
                val linkId = entry.arguments?.getLong("linkId") ?: return@composable
                DetailScreen(
                    linkId = linkId,
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate(Routes.editor(it)) },
                    onDeleted = { },
                    onOpenReader = { navController.navigate(Routes.reader(it)) }
                )
            }
            composable(
                route = Routes.EDITOR,
                arguments = listOf(
                    navArgument("linkId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    }
                )
            ) { entry ->
                val raw = entry.arguments?.getLong("linkId") ?: -1L
                EditorScreen(
                    editingId = raw.takeIf { it > 0 },
                    onBack = { navController.popBackStack() },
                    onSaved = { message ->
                        navController.popBackStack()
                        scope.launch { snackbarHostState.showSnackbar(message) }
                    }
                )
            }
            composable(
                route = Routes.CATEGORY_DETAIL,
                arguments = listOf(
                    navArgument("categoryId") { type = NavType.LongType },
                    navArgument("name") {
                        type = NavType.StringType
                        defaultValue = "分类"
                    }
                )
            ) { entry ->
                val categoryId = entry.arguments?.getLong("categoryId") ?: return@composable
                val name = entry.arguments?.getString("name") ?: "分类"
                CategoryDetailScreen(
                    categoryId = categoryId,
                    categoryName = Uri.decode(name),
                    onBack = { navController.popBackStack() },
                    onOpenDetail = { navController.navigate(Routes.detail(it)) }
                )
            }
            composable(Routes.RULES) {
                CategoryRulesScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = Routes.READER,
                arguments = listOf(navArgument("linkId") { type = NavType.LongType })
            ) { entry ->
                val linkId = entry.arguments?.getLong("linkId") ?: return@composable
                ReaderScreen(
                    linkId = linkId,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = Routes.BATCH,
                arguments = listOf(
                    navArgument("preselectId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    }
                )
            ) { entry ->
                val preselect = entry.arguments?.getLong("preselectId")?.takeIf { it > 0 }
                BatchScreen(
                    preselectId = preselect,
                    onBack = { navController.popBackStack() }
                )
            }
            }
        }
    }
}

private fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
