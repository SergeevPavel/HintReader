package com.hintreader.app.ui.reader

import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.text.TextStyle
import com.hintreader.app.reader.layout.TocItem
import com.hintreader.app.reader.layout.chapterLabel
import com.hintreader.app.reader.layout.tableOfContents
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.hintreader.app.reader.style.Role
import com.hintreader.app.reader.style.StyledBook
import com.hintreader.app.reader.style.note
import com.hintreader.app.settings.FontIds
import com.hintreader.app.settings.TextSettings
import com.hintreader.app.settings.ThemeMode
import com.hintreader.app.ui.settings.ReadingSettingsControls
import com.hintreader.app.ui.settings.SettingsViewModel
import com.hintreader.app.ui.settings.rememberFontFamily
import kotlinx.coroutines.launch

/** Page layout constants (dp/sp); see [PageGeometry]. Side margins: [sideMargin]. */
private val TopMargin = 32.dp
private val FooterHeight = 40.dp
/** Between the last line and the bottom bar while the page is shown between the bars. */
private val FitGap = 8.dp
private const val FIT_MILLIS = 220
/** A release faster than this turns the page even after a short drag (B-10). */
private val FlingVelocity = 300.dp

/** Note marks are small superscripts: taps this close to one still open the note (B-7). */
private val NoteTouchSlop = 20.dp
/** A press this close beside a word still finds it (M3); less than a word gap at reading sizes. */
private val WordTouchSlop = 4.dp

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
    // The page under the slider's thumb while it is dragged (B-30): shown, not yet the reading position.
    var previewPage by remember { mutableStateOf<Int?>(null) }
    SystemBars(visible = barsVisible)
    // While the bars are shown the whole page is drawn between them, smaller (B-72).
    var topBarHeight by remember { mutableIntStateOf(0) }
    var bottomBarHeight by remember { mutableIntStateOf(0) }
    val fitProgress = animateFloatAsState(
        if (barsVisible && topBarHeight > 0 && bottomBarHeight > 0) 1f else 0f,
        tween(FIT_MILLIS),
        label = "page fit",
    )
    // The screen stays on while reading, until 10 minutes without a touch (T16, B-21).
    var touches by remember { mutableIntStateOf(0) }
    KeepScreenOn(touches)
    // Brightness of this window only (B-33).
    val brightness by settings.brightness.collectAsStateWithLifecycle()
    var brightnessDragged by remember { mutableStateOf(false) }
    WindowBrightness(brightness)
    val context = LocalContext.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var tocOpenings by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }

    val density = LocalDensity.current
    // (Re)paginate when the page area or the text settings change; the reading position is kept.
    LaunchedEffect(pageArea, textSettings) {
        val area = pageArea ?: return@LaunchedEffect
        val text = textSettings ?: return@LaunchedEffect
        viewModel.onGeometry(geometryFor(area, density, text))
    }
    val contents = (state as? ReaderState.Ready)?.let { s ->
        remember(s.book, s.pagination) { tableOfContents(s.book.toc, s.pagination, s.book.notesStart) }
    }.orEmpty()
    val fontId = textSettings?.fontId ?: FontIds.DEFAULT
    // The bars line up with the page's text.
    val margin = (state as? ReaderState.Ready)?.let { s ->
        pageArea?.let { with(density) { ((it.width - s.geometry.widthPx) / 2f).toDp() } }
    } ?: 16.dp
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
                items = contents,
                opening = tocOpenings,
                onSelect = { item ->
                    viewModel.goToChapter(item.blockIndex, item.pageIndex)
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
                .onSizeChanged { size -> pageArea = size }
                .brightnessDrag(
                    startLevel = { settings.brightness.value ?: deviceBrightnessLevel(context) },
                    onLevel = { level ->
                        brightnessDragged = true
                        settings.showBrightness(level)
                    },
                    onEnd = {
                        brightnessDragged = false
                        settings.saveBrightness()
                    },
                ),
        ) {
        when (val s = state) {
            is ReaderState.Loading -> LoadingContent(s)
            is ReaderState.Error -> ErrorContent(onBack)
            is ReaderState.Ready -> PageContent(
                state = s.at(previewPage),
                previewing = previewPage != null,
                items = contents,
                fontId = fontId,
                onShowPage = viewModel::showPage,
                onPrevious = viewModel::previousPage,
                onToggleBars = { barsVisible = !barsVisible },
                onNote = { href -> openNote = href },
                pressed = pressed,
                pressedPhrase = lookupWords,
                prepared = prepared,
                // Read while drawing and on touches only: the animation does not recompose the page.
                fit = {
                    val area = pageArea
                    val height = windowHeight
                    if (area == null || height == null) PageFit.Full else with(density) {
                        pageFit(
                            width = area.width.toFloat(),
                            height = area.height - FooterHeight.toPx(),
                            top = (topBarHeight - cutoutTop).toFloat(),
                            bottom = height - bottomBarHeight - cutoutTop - FitGap.toPx(),
                            progress = fitProgress.value,
                        )
                    }
                },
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
            Box(Modifier.onSizeChanged { topBarHeight = it.height }) {
                ReaderTopBar(
                    title = stateTitle(state),
                    fontId = fontId,
                    margin = margin,
                    onBack = onBack,
                    tocEnabled = (state as? ReaderState.Ready)?.complete == true,
                    onToc = {
                        tocOpenings++
                        scope.launch { drawerState.open() }
                    },
                    onSettings = {
                        barsVisible = false
                        settingsOpen = true
                    },
                )
            }
        }
        val ready = state as? ReaderState.Ready
        if (barsVisible && ready != null) {
            Box(Modifier.align(Alignment.BottomCenter).onSizeChanged { bottomBarHeight = it.height }) {
                ReaderBottomBar(ready, contents, fontId, margin, prepared = prepared, onPreview = { previewPage = it }, onGoToPage = viewModel::goToPage)
            }
        }
        if (brightnessDragged) {
            BrightnessIndicator(brightness ?: 0f, Modifier.align(BiasAlignment(0f, -0.5f)))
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
        val brightness by settings.brightness.collectAsStateWithLifecycle()
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
            // No ✕: swipe down, tap outside and Back close it, as the other sheets.
            Text(
                stringResource(R.string.reading_settings_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(vertical = 12.dp),
            )
            BrightnessControl(brightness, settings::showBrightness, settings::saveBrightness)
            ReadingSettingsControls(text, theme, settings::setFontSize, settings::setFont, settings::setTheme)
            TextButton(onClick = onAllSettings, modifier = Modifier.padding(top = 8.dp)) {
                Text(stringResource(R.string.all_settings) + " ›")
            }
        }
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
    /** The slider is being dragged: pages follow one another fast, each alone. */
    previewing: Boolean,
    items: List<TocItem>,
    fontId: String,
    onShowPage: (Int) -> Unit,
    onPrevious: () -> Unit,
    onToggleBars: () -> Unit,
    onNote: (href: String) -> Unit,
    pressed: PressedWord?,
    /** The other words of the expression the pressed word is part of (block offsets, same block). */
    pressedPhrase: List<IntRange>,
    prepared: () -> Float,
    /** Size and place of the page: smaller while the bars are shown. */
    fit: () -> PageFit,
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
    val currentFit by rememberUpdatedState(fit)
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
                            val drawn = currentFit()
                            val point = drawn.toPage(offset)
                            val x = point.x - left
                            val y = point.y - top
                            if (currentRenderer.noteAt(currentPage, x, y, noteSlop / drawn.scale) != null) return@detectTapGestures
                            val hit = currentRenderer.wordAt(currentPage, x, y, wordSlop / drawn.scale) ?: return@detectTapGestures
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            val lineBottom = top + (currentRenderer.wordRects(currentPage, hit).maxOfOrNull { it.bottom } ?: y)
                            pressWord(PressedWord(currentPageIndex, hit, drawn.toScreenY(lineBottom)))
                        },
                    ) { offset ->
                        val drawn = currentFit()
                        val point = drawn.toPage(offset)
                        val note = currentRenderer.noteAt(currentPage, point.x - left, point.y - top, noteSlop / drawn.scale)
                        when {
                            note != null -> openNote(note)
                            offset.x > size.width / 3f && offset.x < size.width * 2f / 3f -> toggle()
                        }
                    }
                },
        ) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val drawn = fit()
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = drawn.scale
                    scaleY = drawn.scale
                    translationX = drawn.left
                    translationY = drawn.top
                },
            ) {
                // Each page in its own graphics layer (B-10): pages are drawn once; animation frames
                // only move the layers. The neighbours are laid out and drawn before a drag starts.
                // While previewing there are no turns to prepare for: the shown page only.
                val center = slider.center
                val reach = if (previewing) 0 else 1
                for (index in center - reach..center + reach) {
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
                                            // A screen's width apart also when drawn smaller: the neighbours stay
                                            // out of sight, and a drag moves the page with the finger.
                                            translationX = (index - slider.scroll) * placeable.width / fit().scale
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
        }
        Footer(
            chapter = chapterLabel(items, state.chapterBlock()) ?: state.title,
            // Page numbers are known once the whole book is paginated (B-1); until then, how
            // far it has got (B-25).
            position = if (state.complete) stringResource(R.string.page_of, state.pageIndex + 1, state.pagination.pageCount) else null,
            prepared = prepared,
            fontId = fontId,
            margin = with(density) { left.toDp() },
        )
    }
}

/** The chapter and the page number, under the page and in the bottom bar alike. */
@Composable
internal fun footerStyle(fontId: String) = TextStyle(fontFamily = rememberFontFamily(fontId), fontSize = 13.sp)

@Composable
private fun Footer(chapter: String, position: String?, prepared: () -> Float, fontId: String, margin: Dp) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(FooterHeight)
            .padding(horizontal = margin),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val style = footerStyle(fontId)
        val color = readerColors().muted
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
