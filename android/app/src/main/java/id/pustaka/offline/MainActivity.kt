package id.pustaka.offline

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import id.pustaka.offline.data.local.model.ReaderTheme
import id.pustaka.offline.data.repository.BookRepository
import id.pustaka.offline.ui.screens.CollectionsScreen
import id.pustaka.offline.ui.screens.ExploreScreen
import id.pustaka.offline.ui.screens.LibraryScreen
import id.pustaka.offline.ui.screens.ReaderScreen
import id.pustaka.offline.ui.theme.PustakaTheme
import id.pustaka.offline.ui.viewmodel.MainViewModel
import id.pustaka.offline.ui.viewmodel.ReaderViewModel
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as PustakaApp

        setContent {
            val prefs by app.readerPreferences.state.collectAsStateWithLifecycle()
            PustakaTheme(darkTheme = prefs.theme == ReaderTheme.DARK) {
                var repository by remember { mutableStateOf<BookRepository?>(null) }
                var progress by remember { mutableFloatStateOf(0f) }
                var initError by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(Unit) {
                    runCatching {
                        app.getOrInitRepository { p -> progress = p }
                    }.onSuccess { repo ->
                        repository = repo
                    }.onFailure { err ->
                        initError = err.localizedMessage ?: "Gagal mengekstrak database lokal."
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    when {
                        initError != null -> {
                            DatabaseInitScreen(
                                message = initError ?: "Terjadi kesalahan",
                                progress = null
                            )
                        }
                        repository == null -> {
                            DatabaseInitScreen(
                                message = "Menyiapkan 7.152 rangkuman buku offline...",
                                progress = progress
                            )
                        }
                        else -> {
                            PustakaNavHost(
                                app = app,
                                repository = repository!!,
                                isDarkMode = prefs.theme == ReaderTheme.DARK,
                                onToggleDarkMode = app.readerPreferences::toggleDarkMode
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DatabaseInitScreen(
    message: String,
    progress: Float?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Pustaka Offline",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (progress != null) {
            Spacer(modifier = Modifier.height(20.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(0.75f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${(progress * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PustakaNavHost(
    app: PustakaApp,
    repository: BookRepository,
    isDarkMode: Boolean,
    onToggleDarkMode: () -> Unit
) {
    val navController = rememberNavController()
    val mainViewModel: MainViewModel = viewModel(
        factory = MainViewModel.Factory(repository)
    )
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    NavHost(
        navController = navController,
        startDestination = "home"
    ) {
        composable("home") {
            Scaffold(
                bottomBar = {
                    NavigationBar {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = { Icon(Icons.Filled.Explore, contentDescription = null) },
                            label = { Text("Eksplorasi") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = { Icon(Icons.Filled.GridView, contentDescription = null) },
                            label = { Text("Koleksi") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = { Icon(Icons.Filled.Bookmarks, contentDescription = null) },
                            label = { Text("Pustakaku") }
                        )
                    }
                }
            ) { innerPadding ->
                when (selectedTab) {
                    0 -> ExploreScreen(
                        viewModel = mainViewModel,
                        onOpenBook = { bookId -> navController.navigate("reader/$bookId") },
                        isDarkMode = isDarkMode,
                        onToggleDarkMode = onToggleDarkMode,
                        modifier = Modifier.padding(innerPadding)
                    )
                    1 -> CollectionsScreen(
                        viewModel = mainViewModel,
                        onSelectCollection = { col ->
                            mainViewModel.selectCollection(col)
                            selectedTab = 0
                        },
                        modifier = Modifier.padding(innerPadding)
                    )
                    else -> LibraryScreen(
                        viewModel = mainViewModel,
                        onOpenBook = { bookId -> navController.navigate("reader/$bookId") },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }

        composable(
            route = "reader/{bookId}",
            arguments = listOf(navArgument("bookId") { type = NavType.IntType })
        ) { backStackEntry ->
            val bookId = backStackEntry.arguments?.getInt("bookId") ?: return@composable
            val readerViewModel: ReaderViewModel = viewModel(
                key = "reader_$bookId",
                factory = ReaderViewModel.Factory(
                    bookId = bookId,
                    repository = repository,
                    readerPreferences = app.readerPreferences
                )
            )
            ReaderScreen(
                viewModel = readerViewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
