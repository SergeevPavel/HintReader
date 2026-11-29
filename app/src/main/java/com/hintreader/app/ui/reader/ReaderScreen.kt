package com.hintreader.app.ui.reader

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.hintreader.app.reader.layout.WordHit
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.graphics.withTranslation
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hintreader.app.R
import com.hintreader.app.reader.layout.PageGeometry
import com.hintreader.app.reader.layout.PageRenderer
import com.hintreader.app.reader.layout.TocItem
import com.hintreader.app.reader.layout.currentTocIndex
import com.hintreader.app.reader.layout.tableOfContents
import com.hintreader.app.reader.style.Role
import com.hintreader.app.reader.style.StyledBook
import com.hintreader.app.reader.style.chapterAt
import com.hintreader.app.reader.style.note
import com.hintreader.app.settings.FontIds
import com.hintreader.app.settings.TextSettings
import com.hintreader.app.settings.ThemeMode
import com.hintreader.app.ui.settings.ReadingSettingsControls
import com.hintreader.app.ui.settings.SettingsViewModel
import com.hintreader.app.ui.settings.rememberFontFamily
import com.hintreader.app.ui.theme.LocalDarkTheme
import kotlinx.coroutines.launch

/** Page layout constants (dp/sp); see [PageGeometry]. Side margins: [sideMargin]. */
private val TopMargin = 32.dp
private val FooterHeight = 40.dp
/** A release faster than this turns the page even after a short drag (B-10). */
private val FlingVelocity = 300.dp

/** Note marks are small superscripts: taps this close to one still open the note (B-7). */
private val NoteTouchSlop = 20.dp
/** A press this close beside a word still finds it (M3); less than a word gap at reading sizes. */
private val WordTouchSlop = 4.dp
private val TocPanelWidth = 400.dp

/**
 * Full-screen reader: system bars hidden; swipe left/right turns pages (no animation);
 * a tap in the middle third shows/hides the top bar and system bars (overlaid, so the page
 * size and pagination do not change).
 */
@Composable
fun ReaderScreen(
    bookId: Long,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    viewModel: ReaderViewModel = viewModel(factory = ReaderViewModel.Factory, key = "reader-$bookId"),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
    val textSettings by settings.text.collectAsStateWithLifecycle()
    val theme by settings.theme.collectAsStateWithLifecycle()
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var openNote by rememberSaveable { mutableStateOf<String?>(null) }
    // The word being translated (M3): highlighted on its page while its articles are shown.
    var pressed by remember { mutableStateOf<PressedWord?>(null) }
    val lookup by viewModel.lookup.collectAsStateWithLifecycle()
    val lookupContext by viewModel.lookupContext.collectAsStateWithLifecycle()
    val explain by viewModel.explain.collectAsStateWithLifecycle()
    val lookupWords by viewModel.lookupWords.collectAsStateWithLifecycle()
    // Read only inside the progress rings (a lambda), so its updates do not recompose the reader.
    val preparation = viewModel.preparation.collectAsStateWithLifecycle()
    val prepared = { preparation.value.done }
    var pageArea by remember { mutableStateOf<IntSize?>(null) }
    var windowHeight by remember { mutableStateOf<Int?>(null) }
    // The page stays out of the display cutout (B-52): see below.
    val cutoutTop = WindowInsets.displayCutout.getTop(LocalDensity.current)
    // Top of the dictionary sheet in the window while it is shown (B-41).
    var sheetTop by remember { mutableStateOf<Float?>(null) }
    var barsVisible by rememberSaveable { mutableStateOf(false) }
    SystemBars(visible = barsVisible)
    // The screen stays on while reading, until 10 minutes without a touch (T16, B-21).
    var touches by remember { mutableIntStateOf(0) }
    KeepScreenOn(touches)
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }

    val density = LocalDensity.current
    // (Re)paginate when the page area or the text settings change; the reading position is kept.
    LaunchedEffect(pageArea, textSettings) {
        val area = pageArea ?: return@LaunchedEffect
        val text = textSettings ?: return@LaunchedEffect
        viewModel.onGeometry(geometryFor(area, density, text))
    }
    // Surface sets the content color (onBackground) for all texts of the reader.
    val colors = readerColors()
    Surface(color = colors.background, contentColor = colors.text, modifier = Modifier.fillMaxSize()) {
    ModalNavigationDrawer(
        drawerState = drawerState,
        // Only the ☰ button opens it: an edge swipe would conflict with page swipes.
        gesturesEnabled = drawerState.isOpen,
        // The sheet must always be composed with its full width: with empty content while
        // loading, the drawer measured 0 wide and stayed drawn open once the book was ready.
        drawerContent = {
            TableOfContentsPanel(
                state = (state as? ReaderState.Ready)?.takeIf { it.complete },
                onSelect = { page ->
                    viewModel.goToPage(page)
                    barsVisible = false
                    scope.launch { drawerState.close() }
                },
            )
        },
    ) {
    Box(
        Modifier
            .fillMaxSize()
            .onAnyTouch { touches++ }
            .onSizeChanged { size -> windowHeight = size.height },
    ) {
        // The page keeps out of the display cutout (camera hole, notch), so no text is drawn
        // under it, and so its size does not change when the bars show or hide: some phones
        // (realme UI) give the window the cutout area only while the status bar is shown, which
        // re-paginated the book on every tap in the middle (B-52). The bars overlay the page.
        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .onSizeChanged { size -> pageArea = size },
        ) {
        when (val s = state) {
            is ReaderState.Loading -> LoadingContent(s)
            is ReaderState.Error -> ErrorContent(onBack)
            is ReaderState.Ready -> PageContent(
                state = s,
                onShowPage = viewModel::showPage,
                onPrevious = viewModel::previousPage,
                onToggleBars = { barsVisible = !barsVisible },
                onNote = { href -> openNote = href },
                pressed = pressed,
                pressedPhrase = lookupWords,
                prepared = prepared,
                // The pressed word's line stays visible above the dictionary sheet (B-41).
                shift = {
                    val top = sheetTop
                    val bottom = pressed?.lineBottom
                    val height = windowHeight?.toFloat()
                    // The sheet's top is in the window; the word's line in the page area, below the cutout.
                    if (top == null || bottom == null || height == null) 0f else wordShift(bottom + cutoutTop, with(density) { WordGap.toPx() }, top, height)
                },
                onWord = { word ->
                    pressed = word
                    viewModel.lookUp(word.hit)
                },
                areaWidth = pageArea?.width ?: s.geometry.widthPx,
            )
        }
        }
        if (barsVisible || state is ReaderState.Error) {
            ReaderTopBar(
                title = stateTitle(state),
                onBack = onBack,
                tocEnabled = (state as? ReaderState.Ready)?.complete == true,
                onToc = { scope.launch { drawerState.open() } },
                onSettings = {
                    barsVisible = false
                    settingsOpen = true
                },
            )
        }
        val ready = state as? ReaderState.Ready
        if (barsVisible && ready != null) {
            Box(Modifier.align(Alignment.BottomCenter)) {
                ReaderBottomBar(ready, prepared = prepared, onGoToPage = viewModel::goToPage)
            }
        }
        val noteHref = openNote
        if (noteHref != null && ready != null) {
            NoteSheet(ready.book, noteHref, fontId = textSettings?.fontId, onClose = { openNote = null }, hideSystemBars = !barsVisible)
        }
        // Shown while the view model holds a result: it survives rotation (the highlight does
        // not, the page is laid out anew).
        val result = lookup
        if (result != null) {
            DictionarySheet(
                result,
                sentence = lookupContext,
                explain = explain,
                onExplain = viewModel::explain,
                fontId = textSettings?.fontId,
                onSheetTop = { sheetTop = it },
                hideSystemBars = !barsVisible,
                onClose = {
                    pressed = null
                    sheetTop = null
                    viewModel.closeLookup()
                },
            )
        }
        val text = textSettings
        val mode = theme
        if (settingsOpen && text != null && mode != null) {
            ReadingSettingsSheet(
                text = text,
                theme = mode,
                settings = settings,
                onAllSettings = {
                    settingsOpen = false
                    onSettings()
                },
                onClose = { settingsOpen = false },
            )
        }
    }
    }
    }
}

/**
 * Reading settings over the lower part of the page (M2 T6a): the page stays visible above and
 * re-flows at once on every change. No scrim, so the page is seen as it will be read. Swipe down,
 * tap outside or Back closes it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReadingSettingsSheet(
    text: TextSettings,
    theme: ThemeMode,
    settings: SettingsViewModel,
    onAllSettings: () -> Unit,
    onClose: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onClose,
        // No half-open state: the sheet is short.
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        scrimColor = Color.Transparent,
    ) {
        // Opened from the top bar, which it closes: the bars are hidden while it is open (B-53).
        SheetSystemBars(hidden = true)
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
            // No ✕: swipe down, tap outside and Back close it, as the other sheets.
            Text(
                stringResource(R.string.reading_settings_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(vertical = 12.dp),
            )
            ReadingSettingsControls(text, theme, settings::setFontSize, settings::setFont, settings::setTheme)
            TextButton(onClick = onAllSettings, modifier = Modifier.padding(top = 8.dp)) {
                Text(stringResource(R.string.all_settings) + " ›")
            }
        }
    }
}

/** Left panel with the top-level table of contents (T9). */
@Composable
private fun TableOfContentsPanel(state: ReaderState.Ready?, onSelect: (pageIndex: Int) -> Unit) {
    ModalDrawerSheet(Modifier.fillMaxWidth(0.85f).widthIn(max = TocPanelWidth)) {
        if (state != null) TableOfContentsList(state, onSelect)
    }
}

@Composable
private fun TableOfContentsList(state: ReaderState.Ready, onSelect: (pageIndex: Int) -> Unit) {
    val items = remember(state.book, state.pagination) { tableOfContents(state.book.toc, state.pagination) }
    val current = currentTocIndex(items, state.pagination.pages[state.pageIndex].start.blockIndex)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (current - 3).coerceAtLeast(0))
    Column {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp)) {
            Text(stringResource(R.string.toc_title), style = MaterialTheme.typography.titleLarge)
            Text(
                state.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        HorizontalDivider()
        if (items.isEmpty()) {
            Text(
                stringResource(R.string.toc_empty),
                modifier = Modifier.padding(24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(state = listState, contentPadding = PaddingValues(vertical = 8.dp)) {
                itemsIndexed(items) { index, item ->
                    TocRow(item, selected = index == current, onClick = { onSelect(item.pageIndex) })
                }
            }
        }
    }
}

@Composable
private fun TocRow(item: TocItem, selected: Boolean, onClick: () -> Unit) {
    val background = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            item.title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(16.dp))
        Text(
            (item.pageIndex + 1).toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun stateTitle(state: ReaderState) = when (state) {
    is ReaderState.Loading -> state.title
    is ReaderState.Error -> state.title
    is ReaderState.Ready -> state.title
}

private fun geometryFor(size: IntSize, density: androidx.compose.ui.unit.Density, text: TextSettings): PageGeometry = with(density) {
    val textSizePx = text.fontSizeSp.sp.toPx()
    PageGeometry(
        widthPx = size.width - 2 * sideMargin(size.width, this.density, textSizePx),
        heightPx = size.height - TopMargin.roundToPx() - FooterHeight.roundToPx(),
        textSizePx = textSizePx,
        density = this.density,
        fontId = text.fontId,
    )
}

@Composable
private fun PageContent(
    state: ReaderState.Ready,
    onShowPage: (Int) -> Unit,
    onPrevious: () -> Unit,
    onToggleBars: () -> Unit,
    onNote: (href: String) -> Unit,
    pressed: PressedWord?,
    /** The other words of the expression the pressed word is part of (block offsets, same block). */
    pressedPhrase: List<IntRange>,
    prepared: () -> Float,
    shift: () -> Float,
    onWord: (PressedWord) -> Unit,
    /** Width of the page area, px (the column and its margins). */
    areaWidth: Int,
) {
    val textColor = LocalContentColor.current.toArgb()
    val renderer = remember(state.book, state.geometry, textColor) { PageRenderer(state.book, state.geometry, textColor) }
    val page = state.pagination.pages[state.pageIndex]
    val density = LocalDensity.current
    // The column is centred in the page area: its side margin follows from the geometry (B-51).
    val left = ((areaWidth - state.geometry.widthPx) / 2f).coerceAtLeast(0f)
    val top = with(density) { TopMargin.toPx() }
    val flingVelocity = with(density) { FlingVelocity.toPx() }
    val showPage by rememberUpdatedState(onShowPage)
    val previous by rememberUpdatedState(onPrevious)
    val toggle by rememberUpdatedState(onToggleBars)
    val openNote by rememberUpdatedState(onNote)
    val pressWord by rememberUpdatedState(onWord)
    val currentPageIndex by rememberUpdatedState(state.pageIndex)
    val haptics = LocalHapticFeedback.current
    // The tap handler is created once: it reads the current page and renderer through these.
    val currentPage by rememberUpdatedState(page)
    val currentRenderer by rememberUpdatedState(renderer)
    val noteSlop = with(density) { NoteTouchSlop.toPx() }
    val wordSlop = with(density) { WordTouchSlop.toPx() }
    val highlight = readerColors().highlight

    // Slide page turn (B-10): see [PageSlider]. Synced before anything below reads it, so a
    // jump or re-pagination never shows a frame of the old position.
    val scope = rememberCoroutineScope()
    val slider = remember { PageSlider(scope, state.pageIndex, state.pagination) }
    slider.sync(state.pageIndex, state.pagination)
    LaunchedEffect(state.pagination) { slider.resumeSettle() }

    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .graphicsLayer { translationY = -shift() }
                .clipToBounds()
                .pointerInput(Unit) {
                    val velocity = VelocityTracker()
                    detectHorizontalDragGestures(
                        onDragStart = {
                            velocity.resetTracking()
                            slider.dragStart()
                        },
                        onDragCancel = { slider.cancel() },
                        onDragEnd = {
                            val v = velocity.calculateVelocity().x
                            // No previous page yet (first pages of a first open): queued.
                            if (slider.release(v, size.width.toFloat(), flingVelocity, showPage)) previous()
                        },
                    ) { change, dx ->
                        change.consume()
                        velocity.addPosition(change.uptimeMillis, change.position)
                        slider.drag(dx, size.width.toFloat())
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = { offset ->
                            // Press and hold a word: its translation (M3). Not on a note mark.
                            val x = offset.x - left
                            val y = offset.y - top
                            if (currentRenderer.noteAt(currentPage, x, y, noteSlop) != null) return@detectTapGestures
                            val hit = currentRenderer.wordAt(currentPage, x, y, wordSlop) ?: return@detectTapGestures
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            val lineBottom = top + (currentRenderer.wordRects(currentPage, hit).maxOfOrNull { it.bottom } ?: y)
                            pressWord(PressedWord(currentPageIndex, hit, lineBottom))
                        },
                    ) { offset ->
                        val note = currentRenderer.noteAt(currentPage, offset.x - left, offset.y - top, noteSlop)
                        when {
                            note != null -> openNote(note)
                            offset.x > size.width / 3f && offset.x < size.width * 2f / 3f -> toggle()
                        }
                    }
                },
        ) {
            // Each page in its own graphics layer (B-10): pages are drawn once; animation frames
            // only move the layers. The neighbours are laid out and drawn before a drag starts.
            val center = slider.center
            for (index in center - 1..center + 1) {
                val shown = state.pagination.pages.getOrNull(index) ?: continue
                key(index) {
                    Canvas(
                        Modifier
                            .fillMaxSize()
                            // Not graphicsLayer { size.width }: the layer's size is 0 on its first
                            // run, which put a new neighbour over the shown page for a frame
                            // (blinks; "jumps back" when turning back). The measured width is
                            // known when the page is placed.
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                layout(placeable.width, placeable.height) {
                                    placeable.placeWithLayer(0, 0) {
                                        translationX = (index - slider.scroll) * placeable.width
                                    }
                                }
                            },
                    ) {
                        drawIntoCanvas { canvas -> canvas.nativeCanvas.withTranslation(left, top) { renderer.draw(this, shown) } }
                    }
                }
            }
            // The pressed word, over the shown page (no page turn is possible under the sheet).
            if (pressed != null && pressed.pageIndex == state.pageIndex) {
                val rects = remember(pressed, pressedPhrase, renderer, page) {
                    renderer.wordRects(page, pressed.hit) +
                        pressedPhrase.filter { pressed.hit.start !in it }.flatMap { renderer.wordRects(page, pressed.hit.copy(start = it.first, end = it.last + 1)) }
                }
                val pad = with(density) { 2.dp.toPx() }
                Canvas(Modifier.fillMaxSize()) {
                    for (r in rects) {
                        drawRoundRect(
                            highlight,
                            topLeft = Offset(left + r.left - pad, top + r.top),
                            size = Size(r.width() + 2 * pad, r.height()),
                            cornerRadius = CornerRadius(pad * 2),
                        )
                    }
                }
            }
        }
        Footer(
            chapter = state.book.chapterAt(page.start.blockIndex) ?: state.title,
            // Page numbers are known once the whole book is paginated (B-1); until then, how
            // far it has got (B-25).
            position = if (state.complete) stringResource(R.string.page_of, state.pageIndex + 1, state.pagination.pageCount) else null,
            prepared = prepared,
            margin = with(density) { left.toDp() },
        )
    }
}

@Composable
private fun Footer(chapter: String, position: String?, prepared: () -> Float, margin: Dp) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(FooterHeight)
            .padding(horizontal = margin),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val style = MaterialTheme.typography.labelMedium
        val color = LocalContentColor.current.copy(alpha = 0.6f)
        Text(chapter, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(16.dp))
        if (position != null) {
            Text(position, style = style, color = color, maxLines = 1)
        } else {
            PreparationRing(prepared, color, size = 12.dp)
        }
    }
}

@Composable
private fun LoadingContent(state: ReaderState.Loading) {
    Column(
        Modifier.fillMaxSize().padding(48.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(state.title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        CircularProgressIndicator()
    }
}

@Composable
private fun ErrorContent(onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(48.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.reader_error), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderTopBar(title: String, onBack: () -> Unit, tocEnabled: Boolean, onToc: () -> Unit, onSettings: () -> Unit) {
    TopAppBar(
        modifier = Modifier.statusBarsPadding(),
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            Row {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                }
                IconButton(onClick = onToc, enabled = tocEnabled) {
                    Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.toc_open))
                }
            }
        },
        actions = {
            IconButton(onClick = onSettings) {
                Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings_title))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.95f),
        ),
    )
}

/** Hides the status and navigation bars while reading; restores them when leaving. */
@Composable
private fun SystemBars(visible: Boolean) {
    val view = LocalView.current
    val activity = view.context as? Activity ?: return
    val controller = remember(activity, view) { WindowCompat.getInsetsController(activity.window, view) }
    val currentVisible by rememberUpdatedState(visible)
    val apply = remember(controller) {
        {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (currentVisible) controller.show(WindowInsetsCompat.Type.systemBars()) else controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
    LaunchedEffect(visible) { apply() }
    // After rotation (activity recreation) the system may restore the bars once the new window
    // is shown; re-apply the wanted state whenever the window gains focus.
    DisposableEffect(view) {
        val listener = android.view.ViewTreeObserver.OnWindowFocusChangeListener { hasFocus -> if (hasFocus) apply() }
        view.viewTreeObserver.addOnWindowFocusChangeListener(listener)
        onDispose { view.viewTreeObserver.removeOnWindowFocusChangeListener(listener) }
    }
    DisposableEffect(controller) {
        onDispose {
            // On rotation the activity is recreated and the new reader hides the bars again;
            // showing them here would race with that, so only restore when really leaving.
            if (!activity.isChangingConfigurations) controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

/**
 * A footnote over the page (B-7): opens at half height at most, a long note can be swiped up
 * to full height and scrolled; swipe down, tap outside or Back (always, also when expanded)
 * closes it. The page does not change.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NoteSheet(book: StyledBook, href: String, fontId: String?, onClose: () -> Unit, hideSystemBars: Boolean = false) {
    val blocks = remember(book, href) { book.note(href) }
    if (blocks == null) {
        LaunchedEffect(href) { onClose() } // a link without a note: nothing to show
        return
    }
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.PartiallyExpanded, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheetState) {
        SheetSystemBars(hidden = hideSystemBars)
        // Back closes the sheet, as in the dictionary sheet: the sheet's own Back only goes from
        // Expanded to half height first.
        BackHandler { scope.launch { sheetState.hide() }.invokeOnCompletion { onClose() } }
        val family = rememberFontFamily(fontId ?: FontIds.DEFAULT)
        Column(
            Modifier
                .testTag(NOTE_TAG)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp)
                .padding(bottom = 32.dp),
        ) {
            for (block in blocks) {
                val title = block.role == Role.SectionTitle || block.role == Role.Subtitle
                Text(
                    block.text,
                    fontFamily = family,
                    fontSize = 18.sp,
                    lineHeight = 1.4.em,
                    fontWeight = if (title) FontWeight.Bold else null,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }
    }
}

/** A pressed word and the page it is on. */
/** [lineBottom]: bottom of the word's (last) line in the page area, px. */
internal data class PressedWord(val pageIndex: Int, val hit: WordHit, val lineBottom: Float)

/** Space kept between the pressed word's line and the dictionary sheet (B-41). */
private val WordGap = 16.dp

/** Test tag of the scrollable note text (UI tests). */
internal const val NOTE_TAG = "note"
