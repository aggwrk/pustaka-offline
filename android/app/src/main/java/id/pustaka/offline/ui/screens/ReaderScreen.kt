package id.pustaka.offline.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.pustaka.offline.data.local.model.ReaderFont
import id.pustaka.offline.data.local.model.ReaderTheme
import id.pustaka.offline.ui.components.OfflineBookCover
import id.pustaka.offline.ui.reader.MarkdownBlock
import id.pustaka.offline.ui.viewmodel.ReaderViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class ReaderPalette(
    val bg: Color,
    val surfaceCard: Color,
    val text: Color,
    val muted: Color,
    val accent: Color
)

private fun paletteFor(theme: ReaderTheme): ReaderPalette = when (theme) {
    ReaderTheme.LIGHT -> ReaderPalette(
        bg = Color(0xFFFAF9F6),
        surfaceCard = Color(0xFFF0EDE5),
        text = Color(0xFF1D1C19),
        muted = Color(0xFF615D54),
        accent = Color(0xFF8C4A1F)
    )
    ReaderTheme.SEPIA -> ReaderPalette(
        bg = Color(0xFFF4ECD8),
        surfaceCard = Color(0xFFE9DEC3),
        text = Color(0xFF33291E),
        muted = Color(0xFF6D5D49),
        accent = Color(0xFF8C4A1F)
    )
    ReaderTheme.DARK -> ReaderPalette(
        bg = Color(0xFF121210),
        surfaceCard = Color(0xFF1E1D1A),
        text = Color(0xFFE7E2D8),
        muted = Color(0xFFA69F93),
        accent = Color(0xFFE5A472)
    )
}

/**
 * Replaces the default Android floating toolbar so our compact custom popup
 * (Salin, Simpan Quote, Bagikan) tracks the live `SelectionContainer` selection bounds.
 */
private class ReaderTextToolbar : TextToolbar {
    var rect by mutableStateOf<Rect?>(null)
        private set
    var onCopyRequested by mutableStateOf<(() -> Unit)?>(null)
        private set
    override var status by mutableStateOf(TextToolbarStatus.Hidden)
        private set

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {
        this.rect = rect
        this.onCopyRequested = onCopyRequested
        this.status = if (onCopyRequested != null) TextToolbarStatus.Shown else TextToolbarStatus.Hidden
    }

    override fun hide() {
        status = TextToolbarStatus.Hidden
        rect = null
        onCopyRequested = null
    }
}

/**
 * Allows `Simpan Quote` and `Bagikan` to extract the selected text from Compose's
 * `SelectionManager` without overwriting the user's real system clipboard.
 */
private class InterceptingClipboardManager(
    private val delegate: ClipboardManager
) : ClipboardManager {
    private var nextCapture: ((String) -> Unit)? = null

    fun captureNext(onCaptured: (String) -> Unit) {
        nextCapture = onCaptured
    }

    fun clearInterceptor() {
        nextCapture = null
    }

    override fun getText(): AnnotatedString? = delegate.getText()

    override fun hasText(): Boolean = delegate.hasText()

    override fun setText(annotatedString: AnnotatedString) {
        val capture = nextCapture
        if (capture != null) {
            nextCapture = null
            capture(annotatedString.text)
        } else {
            delegate.setText(annotatedString)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val palette = paletteFor(prefs.theme)
    val fontFamily = if (prefs.font == ReaderFont.SERIF) FontFamily.Serif else FontFamily.SansSerif

    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val systemClipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val density = LocalDensity.current

    val readerToolbar = remember { ReaderTextToolbar() }
    val interceptingClipboard = remember(systemClipboard) { InterceptingClipboardManager(systemClipboard) }
    val headingPositions = remember(state.book?.id) { mutableStateMapOf<Int, Float>() }

    var showSettings by remember { mutableStateOf(false) }
    var showToc by remember { mutableStateOf(false) }

    val scrollProgress by remember {
        derivedStateOf {
            val max = scrollState.maxValue
            if (max <= 0 || max == Int.MAX_VALUE) 0f
            else (scrollState.value.toFloat() / max).coerceIn(0f, 1f)
        }
    }

    // Restore exact last reading position once content layout is measured
    var hasRestoredPosition by remember(state.book?.id) { mutableStateOf(false) }
    LaunchedEffect(state.isLoading, state.positionLoaded, state.book?.id) {
        if (!hasRestoredPosition && !state.isLoading && state.positionLoaded && state.book != null) {
            val maxVal = snapshotFlow { scrollState.maxValue }.first { it != Int.MAX_VALUE }
            val saved = state.savedPosition
            val targetY = when {
                saved != null && saved.itemIndex == 0 && saved.itemOffset > 0 ->
                    saved.itemOffset.coerceIn(0, maxVal)
                (state.book?.scrollProgress ?: 0f) > 0.02f && maxVal > 0 ->
                    ((state.book!!.scrollProgress) * maxVal).roundToInt().coerceIn(0, maxVal)
                else -> 0
            }
            if (targetY > 0) {
                scrollState.scrollTo(targetY)
            }
            hasRestoredPosition = true
        }
    }

    // Save reading position periodically while scrolling (after restore finishes)
    LaunchedEffect(scrollState, hasRestoredPosition) {
        if (!hasRestoredPosition) return@LaunchedEffect
        snapshotFlow { scrollState.value }
            .debounce(450)
            .distinctUntilChanged()
            .collect { yOffset ->
                viewModel.saveReadingPosition(scrollProgress, 0, yOffset)
            }
    }

    // Guarantee final position is saved immediately when user leaves ReaderScreen
    val currentRestored by rememberUpdatedState(hasRestoredPosition)
    val currentBookPresent by rememberUpdatedState(state.book != null)
    DisposableEffect(state.book?.id) {
        onDispose {
            if (currentRestored && currentBookPresent) {
                viewModel.saveReadingPosition(
                    progress = scrollProgress,
                    itemIndex = 0,
                    itemOffset = scrollState.value
                )
            }
        }
    }

    fun consumeSelectedText(onSelected: (String) -> Unit) {
        var captured: String? = null
        interceptingClipboard.captureNext { captured = it }
        try {
            readerToolbar.onCopyRequested?.invoke()
        } finally {
            interceptingClipboard.clearInterceptor()
        }
        val text = captured?.trim().orEmpty()
        if (text.isNotEmpty()) {
            onSelected(text)
        }
    }

    Scaffold(
        containerColor = palette.bg,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = palette.bg,
                        titleContentColor = palette.text,
                        navigationIconContentColor = palette.text,
                        actionIconContentColor = palette.text
                    ),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                        }
                    },
                    title = {
                        state.book?.let { b ->
                            val remainingMin = ((1f - scrollProgress) * b.readMinutes).roundToInt().coerceAtLeast(1)
                            Column {
                                Text(
                                    text = b.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.text
                                )
                                Text(
                                    text = if (b.isRead) "Sudah selesai dibaca" else "Estimasi sisa ~$remainingMin menit",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.muted
                                )
                            }
                        }
                    },
                    actions = {
                        if (state.tocEntries.isNotEmpty()) {
                            IconButton(onClick = { showToc = true }) {
                                Icon(Icons.AutoMirrored.Filled.FormatListBulleted, contentDescription = "Daftar isi")
                            }
                        }
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Filled.TextFields, contentDescription = "Pengaturan baca")
                        }
                        state.book?.let { b ->
                            IconButton(onClick = viewModel::toggleBookmark) {
                                Icon(
                                    imageVector = if (b.isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = "Bookmark",
                                    tint = if (b.isBookmarked) palette.accent else palette.text
                                )
                            }
                        }
                    }
                )
                LinearProgressIndicator(
                    progress = { scrollProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = palette.accent,
                    trackColor = palette.surfaceCard
                )
            }
        }
    ) { padding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = palette.accent)
            }
        } else {
            val book = state.book
            if (book == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Buku tidak ditemukan.", color = palette.text)
                }
            } else {
                var containerRootPos by remember { mutableStateOf(Offset.Zero) }
                var containerSize by remember { mutableStateOf(IntSize.Zero) }
                var popupSize by remember { mutableStateOf(IntSize.Zero) }

                val selectionColors = TextSelectionColors(
                    handleColor = palette.accent,
                    backgroundColor = palette.accent.copy(alpha = 0.28f)
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .onGloballyPositioned { coords ->
                            containerRootPos = coords.positionInRoot()
                            containerSize = coords.size
                        }
                ) {
                    CompositionLocalProvider(
                        LocalTextToolbar provides readerToolbar,
                        LocalClipboardManager provides interceptingClipboard,
                        LocalTextSelectionColors provides selectionColors
                    ) {
                        SelectionContainer {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(scrollState)
                                    .padding(horizontal = 20.dp, vertical = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Hero Header
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    DisableSelection {
                                        OfflineBookCover(
                                            title = book.title,
                                            author = book.author,
                                            paletteIndex = book.coverPalette,
                                            width = 104.dp,
                                            height = 156.dp
                                        )
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = palette.surfaceCard
                                        ) {
                                            Text(
                                                text = book.categories,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.accent,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                    }
                                    Text(
                                        text = book.title,
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = (prefs.fontSizeSp + 8f).sp,
                                        lineHeight = (prefs.fontSizeSp + 14f).sp,
                                        color = palette.text
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "oleh ${book.author} · ${book.readMinutes} menit baca (${book.wordCount} kata)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.muted
                                    )
                                    if (book.subtitle.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = book.subtitle,
                                            fontFamily = fontFamily,
                                            fontStyle = FontStyle.Italic,
                                            fontSize = prefs.fontSizeSp.sp,
                                            lineHeight = (prefs.fontSizeSp * 1.45f).sp,
                                            color = palette.muted
                                        )
                                    }
                                }

                                // Key Takeaways Card
                                if (state.takeaways.isNotEmpty()) {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = palette.surfaceCard)
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Text(
                                                text = "Poin Utama (Key Takeaways)",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.accent
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            state.takeaways.forEachIndexed { i, point ->
                                                Row(
                                                    modifier = Modifier.padding(vertical = 3.dp),
                                                    verticalAlignment = Alignment.Top
                                                ) {
                                                    DisableSelection {
                                                        Text(
                                                            text = "${i + 1}. ",
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontSize = (prefs.fontSizeSp - 1.5f).sp,
                                                            color = palette.accent
                                                        )
                                                    }
                                                    Text(
                                                        text = parseInlineFormatting(point),
                                                        fontFamily = fontFamily,
                                                        fontSize = (prefs.fontSizeSp - 1.5f).sp,
                                                        lineHeight = ((prefs.fontSizeSp - 1.5f) * 1.45f).sp,
                                                        color = palette.text,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Markdown Blocks (all selectable directly in-place across paragraphs)
                                state.blocks.forEachIndexed { idx, block ->
                                    val blockModifier = if (block is MarkdownBlock.Heading && block.level <= 2) {
                                        Modifier.onGloballyPositioned { coords ->
                                            headingPositions[idx] = coords.positionInParent().y
                                        }
                                    } else {
                                        Modifier
                                    }
                                    MarkdownBlockView(
                                        block = block,
                                        fontSizeSp = prefs.fontSizeSp,
                                        fontFamily = fontFamily,
                                        palette = palette,
                                        modifier = blockModifier
                                    )
                                }

                                // Footer Completion Action (excluded from text selection)
                                DisableSelection {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    HorizontalDivider(color = palette.surfaceCard)
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = viewModel::toggleBookmark,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = if (book.isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(if (book.isBookmarked) "Tersimpan" else "Simpan")
                                        }
                                        Button(
                                            onClick = viewModel::toggleRead,
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (book.isRead) Color(0xFF2E7D32) else palette.accent
                                            )
                                        ) {
                                            Icon(
                                                imageVector = if (book.isRead) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(if (book.isRead) "Sudah Dibaca" else "Tandai Selesai")
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(32.dp))
                                }
                            }
                        }
                    }

                    // Compact Floating Popup for inline selection: Salin | Simpan Quote | Bagikan
                    val menuRect = readerToolbar.rect
                    if (readerToolbar.status == TextToolbarStatus.Shown && menuRect != null) {
                        val marginPx = with(density) { 10.dp.roundToPx() }
                        val gapAbovePx = with(density) { 12.dp.roundToPx() }
                        val gapBelowPx = with(density) { 36.dp.roundToPx() }

                        val selCenterX = ((menuRect.left + menuRect.right) / 2f) - containerRootPos.x
                        val selTopY = menuRect.top - containerRootPos.y
                        val selBottomY = menuRect.bottom - containerRootPos.y

                        val maxX = (containerSize.width - popupSize.width - marginPx).coerceAtLeast(marginPx)
                        val xPx = (selCenterX - popupSize.width / 2f).roundToInt().coerceIn(marginPx, maxX)

                        val preferAboveY = (selTopY - popupSize.height - gapAbovePx).roundToInt()
                        val fallbackBelowY = (selBottomY + gapBelowPx).roundToInt()
                        val maxY = (containerSize.height - popupSize.height - marginPx).coerceAtLeast(marginPx)
                        val yPx = if (preferAboveY >= marginPx) preferAboveY else fallbackBelowY.coerceIn(marginPx, maxY)

                        val pillBg = if (prefs.theme == ReaderTheme.DARK) Color(0xFF2D2B28) else Color(0xFF201E1C)
                        val pillFg = Color(0xFFFAF8F4)

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = pillBg,
                            contentColor = pillFg,
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .onSizeChanged { popupSize = it }
                                .offset { IntOffset(xPx, yPx) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        readerToolbar.onCopyRequested?.invoke()
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Teks disalin ke clipboard")
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = null,
                                        tint = pillFg,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Salin", color = pillFg, style = MaterialTheme.typography.labelLarge)
                                }

                                VerticalDivider(
                                    modifier = Modifier.height(18.dp),
                                    color = pillFg.copy(alpha = 0.22f)
                                )

                                TextButton(
                                    onClick = {
                                        consumeSelectedText { selected ->
                                            viewModel.saveQuote(selected) { inserted ->
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        if (inserted) "Quote disimpan ke Pustakaku"
                                                        else "Quote ini sudah tersimpan"
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FormatQuote,
                                        contentDescription = null,
                                        tint = Color(0xFFE5A472),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Simpan Quote", color = pillFg, style = MaterialTheme.typography.labelLarge)
                                }

                                VerticalDivider(
                                    modifier = Modifier.height(18.dp),
                                    color = pillFg.copy(alpha = 0.22f)
                                )

                                TextButton(
                                    onClick = {
                                        consumeSelectedText { selected ->
                                            val shareBody = "\"$selected\"\n\n— ${book.author} (${book.title})"
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, shareBody)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Bagikan Kutipan"))
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = null,
                                        tint = pillFg,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Bagikan", color = pillFg, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }

                if (showToc) {
                    ModalBottomSheet(onDismissRequest = { showToc = false }) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Daftar Isi",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            LazyColumn(modifier = Modifier.height(380.dp)) {
                                items(state.tocEntries) { (blockIdx, heading) ->
                                    ListItem(
                                        headlineContent = { Text(heading) },
                                        modifier = Modifier.clickable {
                                            showToc = false
                                            scope.launch {
                                                val targetY = headingPositions[blockIdx]?.roundToInt() ?: 0
                                                scrollState.animateScrollTo(targetY.coerceIn(0, scrollState.maxValue))
                                            }
                                        }
                                    )
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        ModalBottomSheet(onDismissRequest = { showSettings = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Tampilan Baca", style = MaterialTheme.typography.titleLarge)

                Column {
                    Text(
                        text = "Ukuran Font: ${prefs.fontSizeSp.roundToInt()} sp",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Slider(
                        value = prefs.fontSizeSp,
                        onValueChange = viewModel::setFontSize,
                        valueRange = 14f..24f,
                        steps = 9
                    )
                }

                Column {
                    Text("Tema Baca", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReaderTheme.entries.forEach { theme ->
                            FilterChip(
                                selected = prefs.theme == theme,
                                onClick = { viewModel.setTheme(theme) },
                                label = { Text(theme.label) }
                            )
                        }
                    }
                }

                Column {
                    Text("Jenis Huruf", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReaderFont.entries.forEach { font ->
                            FilterChip(
                                selected = prefs.font == font,
                                onClick = { viewModel.setFont(font) },
                                label = { Text(font.label) }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun MarkdownBlockView(
    block: MarkdownBlock,
    fontSizeSp: Float,
    fontFamily: FontFamily,
    palette: ReaderPalette,
    modifier: Modifier = Modifier
) {
    val lineHeight = (fontSizeSp * 1.6f).sp

    when (block) {
        is MarkdownBlock.Heading -> {
            val size = when (block.level) {
                2 -> fontSizeSp + 4.5f
                3 -> fontSizeSp + 2.5f
                else -> fontSizeSp + 1f
            }
            Text(
                text = parseInlineFormatting(block.text),
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = size.sp,
                lineHeight = (size * 1.35f).sp,
                color = palette.text,
                modifier = modifier.padding(top = 10.dp, bottom = 2.dp)
            )
        }
        is MarkdownBlock.Paragraph -> {
            Text(
                text = parseInlineFormatting(block.text),
                fontFamily = fontFamily,
                fontSize = fontSizeSp.sp,
                lineHeight = lineHeight,
                color = palette.text,
                modifier = modifier
            )
        }
        is MarkdownBlock.BulletItem -> {
            Row(
                modifier = modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                DisableSelection {
                    Text(
                        text = "•  ",
                        fontSize = fontSizeSp.sp,
                        lineHeight = lineHeight,
                        color = palette.accent,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = parseInlineFormatting(block.text),
                    fontFamily = fontFamily,
                    fontSize = fontSizeSp.sp,
                    lineHeight = lineHeight,
                    color = palette.text,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        is MarkdownBlock.OrderedItem -> {
            Row(
                modifier = modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                DisableSelection {
                    Text(
                        text = "${block.number}. ",
                        fontSize = fontSizeSp.sp,
                        lineHeight = lineHeight,
                        color = palette.accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = parseInlineFormatting(block.text),
                    fontFamily = fontFamily,
                    fontSize = fontSizeSp.sp,
                    lineHeight = lineHeight,
                    color = palette.text,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        is MarkdownBlock.Quote -> {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .background(palette.surfaceCard, RoundedCornerShape(8.dp))
                    .padding(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(24.dp)
                        .background(palette.accent)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = parseInlineFormatting(block.text),
                    fontFamily = fontFamily,
                    fontStyle = FontStyle.Italic,
                    fontSize = fontSizeSp.sp,
                    lineHeight = lineHeight,
                    color = palette.text,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        MarkdownBlock.Divider -> {
            HorizontalDivider(
                modifier = modifier.padding(vertical = 8.dp),
                color = palette.surfaceCard
            )
        }
    }
}

private fun parseInlineFormatting(text: String): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        val n = text.length
        while (i < n) {
            when {
                i + 1 < n && text[i] == '*' && text[i + 1] == '*' -> {
                    val end = text.indexOf("**", i + 2)
                    if (end != -1) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append(text.substring(i + 2, end))
                        }
                        i = end + 2
                    } else {
                        append("**")
                        i += 2
                    }
                }
                text[i] == '*' -> {
                    val end = text.indexOf('*', i + 1)
                    if (end != -1 && end > i + 1) {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            append(text.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        append('*')
                        i++
                    }
                }
                else -> {
                    append(text[i])
                    i++
                }
            }
        }
    }
}
