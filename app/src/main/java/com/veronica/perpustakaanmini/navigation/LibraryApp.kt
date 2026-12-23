package com.veronica.perpustakaanmini.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.veronica.perpustakaanmini.data.BookRepository
import com.veronica.perpustakaanmini.data.local.LibraryDatabase
import com.veronica.perpustakaanmini.data.remote.RemoteCatalogRepository
import com.veronica.perpustakaanmini.notifications.LibraryNotifier
import com.veronica.perpustakaanmini.ui.BookDetailScreen
import com.veronica.perpustakaanmini.ui.BookFormScreen
import com.veronica.perpustakaanmini.ui.BookListScreen
import com.veronica.perpustakaanmini.ui.FavoritesScreen
import com.veronica.perpustakaanmini.ui.HomeScreen
import com.veronica.perpustakaanmini.ui.OnlineBookDetailScreen
import com.veronica.perpustakaanmini.ui.OnlineCatalogScreen
import com.veronica.perpustakaanmini.viewmodel.LibraryViewModel
import com.veronica.perpustakaanmini.viewmodel.LibraryViewModelFactory
import com.veronica.perpustakaanmini.viewmodel.OnlineCatalogViewModel
import com.veronica.perpustakaanmini.viewmodel.OnlineCatalogViewModelFactory
import kotlinx.coroutines.launch

private const val HOME = "home"
private const val CATALOG = "catalog"
private const val FAVORITES = "favorites"
private const val DETAIL = "detail/{bookId}"
private const val FORM = "form?bookId={bookId}"
private const val ONLINE = "online"
private const val ONLINE_DETAIL = "online-detail/{workId}"

private data class MainTab(
    val route: String,
    val label: String,
    val marker: String
)

private val mainTabs = listOf(
    MainTab(HOME, "Beranda", "B"),
    MainTab(CATALOG, "Katalog", "K"),
    MainTab(FAVORITES, "Favorit", "F"),
    MainTab(ONLINE, "Online", "O")
)

@Composable
fun LibraryApp() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val repository = remember(appContext) {
        BookRepository(LibraryDatabase.getInstance(appContext).bookDao())
    }
    val vm: LibraryViewModel = viewModel(factory = LibraryViewModelFactory(repository))
    val state by vm.uiState.collectAsStateWithLifecycle()

    val remoteRepository = remember { RemoteCatalogRepository.create() }
    val onlineVm: OnlineCatalogViewModel = viewModel(
        factory = OnlineCatalogViewModelFactory(remoteRepository)
    )
    val onlineState by onlineVm.uiState.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    fun showMessage(message: String) {
        coroutineScope.launch { snackbarHostState.showSnackbar(message) }
    }

    var pendingMessage by remember {
        mutableStateOf<Pair<String, String>?>(null)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val info = pendingMessage
        pendingMessage = null
        if (granted && info != null) {
            LibraryNotifier.show(context, info.first, info.second)
        } else if (!granted) {
            showMessage("Izin notifikasi ditolak; aplikasi tetap berjalan")
        }
    }

    fun notifyOrRequest(title: String, message: String) {
        if (LibraryNotifier.hasPermission(context)) {
            LibraryNotifier.show(context, title, message)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingMessage = title to message
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    MaterialTheme {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (mainTabs.any { it.route == currentRoute }) {
                    NavigationBar {
                        mainTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateToTab(tab.route) },
                                icon = { Text(tab.marker) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = HOME,
                modifier = Modifier.padding(innerPadding)
            ) {
                composable(HOME) {
                    HomeScreen(
                        totalBooks = state.books.size,
                        totalFavorites = state.favoriteBooks.size,
                        onOpenCatalog = { navigateToTab(CATALOG) },
                        onAddBook = { navController.navigate("form") },
                        onSeedDemo = vm::loadDemoBooks,
                        onTestNotification = {
                            notifyOrRequest("Demo Perpustakaan", "Notifikasi lokal sudah aktif")
                            showMessage("Perintah notifikasi diproses")
                        }
                    )
                }
                composable(CATALOG) {
                    BookListScreen(
                        books = state.visibleBooks,
                        searchQuery = state.searchQuery,
                        favoriteIds = state.favoriteIds,
                        onQueryChange = vm::updateSearchQuery,
                        onBookClick = { id -> navController.navigate("detail/$id") },
                        onToggleFavorite = vm::toggleFavorite,
                        onAddBook = { navController.navigate("form") }
                    )
                }
                composable(FAVORITES) {
                    FavoritesScreen(
                        favoriteBooks = state.favoriteBooks,
                        onBookClick = { id -> navController.navigate("detail/$id") },
                        onRemoveFavorite = vm::toggleFavorite
                    )
                }
                composable(ONLINE) {
                    OnlineCatalogScreen(
                        state = onlineState,
                        onQueryChange = onlineVm::updateQuery,
                        onSearch = onlineVm::searchBooks,
                        onBookClick = { navController.navigate("online-detail/$it") }
                    )
                }
                composable(
                    ONLINE_DETAIL,
                    arguments = listOf(navArgument("workId") { type = NavType.StringType })
                ) { entry ->
                    val workId = entry.arguments?.getString("workId")
                    val selected = onlineState.books.firstOrNull { it.workId == workId }
                    OnlineBookDetailScreen(
                        book = selected,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(
                    DETAIL,
                    arguments = listOf(navArgument("bookId") { type = NavType.StringType })
                ) { entry ->
                    val bookId = entry.arguments?.getString("bookId")
                    val book = state.books.firstOrNull { it.id == bookId }
                    BookDetailScreen(
                        book = book,
                        isFavorite = book != null && book.id in state.favoriteIds,
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate("form?bookId=$it") },
                        onDelete = { id ->
                            vm.deleteBookWithResult(
                                id,
                                onSuccess = {
                                    navController.popBackStack()
                                    showMessage("Buku berhasil dihapus dari Room")
                                },
                                onFailure = {
                                    showMessage("Gagal menghapus: $it")
                                }
                            )
                        },
                        onToggleFavorite = vm::toggleFavorite
                    )
                }
                composable(
                    FORM,
                    arguments = listOf(navArgument("bookId") {
                        type = NavType.StringType
                        defaultValue = ""
                    })
                ) { entry ->
                    val bookId = entry.arguments?.getString("bookId").orEmpty()
                    val selected = state.books.firstOrNull { it.id == bookId }
                    if (bookId.isNotEmpty() && selected == null) {
                        Text(if (state.isLoading) "Memuat buku..." else "Buku tidak ditemukan")
                    } else {
                        BookFormScreen(
                            book = selected,
                            onSave = { book ->
                                vm.saveBookWithResult(
                                    book,
                                    onSuccess = {
                                        navController.popBackStack()
                                        showMessage("Buku ${book.title} berhasil disimpan ke Room")
                                        notifyOrRequest(
                                            "Buku Berhasil Disimpan",
                                            "Judul buku: ${book.title}"
                                        )
                                    },
                                    onFailure = {
                                        showMessage("Gagal menyimpan: $it")
                                    }
                                )
                            },
                            onCancel = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
