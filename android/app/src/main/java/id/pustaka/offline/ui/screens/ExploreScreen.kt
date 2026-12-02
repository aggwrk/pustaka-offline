package id.pustaka.offline.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import id.pustaka.offline.ui.components.BookSummaryCard
import id.pustaka.offline.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    viewModel: MainViewModel,
    onOpenBook: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isDarkMode: Boolean = false,
    onToggleDarkMode: () -> Unit = {}
) {
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCollection by viewModel.selectedCollection.collectAsStateWithLifecycle()
    val selectedAuthor by viewModel.selectedAuthor.collectAsStateWithLifecycle()
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val authors by viewModel.authors.collectAsStateWithLifecycle()
    val authorSheetQuery by viewModel.authorSheetQuery.collectAsStateWithLifecycle()
    val stats by viewModel.libraryStats.collectAsStateWithLifecycle()

    val books = viewModel.exploreBooks.collectAsLazyPagingItems()
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    var showAuthorSheet by remember { mutableStateOf(false) }

    val currentFilterKey = Triple(searchQuery.trim(), selectedCollection?.id, selectedAuthor)
    var lastFilterKey by remember { mutableStateOf(currentFilterKey) }
    var pendingScrollToTop by remember { mutableStateOf(false) }
    LaunchedEffect(currentFilterKey) {
        if (currentFilterKey != lastFilterKey) {
            lastFilterKey = currentFilterKey
            pendingScrollToTop = true
        }
    }
    LaunchedEffect(books.loadState.refresh) {
        if (pendingScrollToTop && books.loadState.refresh is LoadState.NotLoading) {
            listState.scrollToItem(0)
            pendingScrollToTop = false
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pustaka Offline",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${stats.totalBooks} rangkuman buku tersedia offline",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalIconButton(
                    onClick = onToggleDarkMode,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (isDarkMode) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                        contentDescription = if (isDarkMode) "Aktifkan mode terang" else "Aktifkan mode gelap",
                        modifier = Modifier.size(18.dp)
                    )
                }
                AssistChip(
                    onClick = { viewModel.openRandomBook(onOpenBook) },
                    label = { Text("Acak") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Casino,
                            contentDescription = "Buku acak",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }
        }

        // FTS5 Search Input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = viewModel::setSearchQuery,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            placeholder = { Text("Cari judul, penulis, topik, atau isi...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Hapus pencarian")
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            shape = RoundedCornerShape(14.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Author Filter & Category Filter Bar
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                FilterChip(
                    selected = selectedAuthor != null,
                    onClick = { showAuthorSheet = true },
                    label = {
                        Text(
                            text = selectedAuthor ?: "Author",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (selectedAuthor != null) Icons.Filled.Person else Icons.Outlined.FilterList,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    trailingIcon = if (selectedAuthor != null) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Hapus filter author",
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { viewModel.selectAuthor(null) }
                            )
                        }
                    } else null
                )
            }
            item {
                FilterChip(
                    selected = selectedCollection == null,
                    onClick = { viewModel.selectCollection(null) },
                    label = { Text("Semua Kategori") }
                )
            }
            items(collections, key = { it.id }) { collection ->
                FilterChip(
                    selected = selectedCollection?.id == collection.id,
                    onClick = {
                        if (selectedCollection?.id == collection.id) {
                            viewModel.selectCollection(null)
                        } else {
                            viewModel.selectCollection(collection)
                        }
                    },
                    label = { Text("${collection.name} (${collection.bookCount})") }
                )
            }
        }

        if (searchQuery.isNotBlank() || selectedCollection != null || selectedAuthor != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val statusLabel = buildString {
                    if (searchQuery.isNotBlank()) {
                        append("Pencarian \"${searchQuery.trim()}\"")
                    } else {
                        append("Filter aktif")
                    }
                    if (books.loadState.refresh is LoadState.NotLoading) {
                        val suffix = if (books.loadState.append.endOfPaginationReached) "" else "+"
                        append(" (${books.itemCount}$suffix)")
                    }
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = viewModel::clearAllFilters) {
                    Text("Reset Filter")
                }
            }
        } else {
            Spacer(modifier = Modifier.height(6.dp))
        }

        // Paging 3 Book List
        val refreshState = books.loadState.refresh
        if (refreshState is LoadState.Loading && books.itemCount > 0) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        if (refreshState is LoadState.Loading && books.itemCount == 0) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (refreshState is LoadState.Error && books.itemCount == 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Gagal memuat hasil pencarian",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Terjadi kendala saat mencari buku. Silakan coba lagi.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(onClick = { books.retry() }) {
                        Text("Coba Lagi")
                    }
                }
            }
        } else if (refreshState is LoadState.NotLoading && books.itemCount == 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Tidak ada buku yang cocok",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Coba kata kunci lain atau reset filter kategori/penulis.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    count = books.itemCount,
                    key = books.itemKey { it.id }
                ) { index ->
                    val book = books[index]
                    if (book != null) {
                        BookSummaryCard(
                            book = book,
                            onClick = { onOpenBook(book.id) },
                            onToggleBookmark = { viewModel.toggleBookmark(book.id) }
                        )
                    }
                }

                if (books.loadState.append is LoadState.Loading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                }
            }
        }
    }

    if (showAuthorSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAuthorSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(500.dp)
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Filter Penulis (Author)",
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (selectedAuthor != null) {
                        TextButton(onClick = {
                            viewModel.selectAuthor(null)
                            showAuthorSheet = false
                        }) {
                            Text("Semua Penulis")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = authorSheetQuery,
                    onValueChange = viewModel::setAuthorSheetQuery,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Cari nama penulis...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(authors, key = { it.author }) { item ->
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = item.author,
                                    fontWeight = if (selectedAuthor == item.author) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            trailingContent = {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = "${item.bookCount} buku",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            },
                            modifier = Modifier.clickable {
                                viewModel.selectAuthor(item.author)
                                showAuthorSheet = false
                            }
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
