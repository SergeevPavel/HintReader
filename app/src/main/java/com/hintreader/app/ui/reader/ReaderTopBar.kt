package com.hintreader.app.ui.reader

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hintreader.app.R
import com.hintreader.app.ui.settings.rememberFontFamily

private val BarHeight = 56.dp
private val ButtonSize = 48.dp
/** From a button's edge to its icon: the icons line up with the page's text. */
private val IconInset = 12.dp

/**
 * The book's name as a running title, in the page's colours and the reading font (B-46).
 * [margin]: the page's side margin.
 */
@Composable
internal fun ReaderTopBar(
    title: String,
    fontId: String,
    margin: Dp,
    onBack: () -> Unit,
    tocEnabled: Boolean,
    onToc: () -> Unit,
    onSettings: () -> Unit,
) {
    val colors = readerColors()
    // A Surface: it keeps touches from the page below.
    Surface(color = colors.background, contentColor = colors.text) {
        Column {
            Row(
                Modifier
                    .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .fillMaxWidth()
                    .height(BarHeight)
                    .padding(horizontal = (margin - IconInset).coerceAtLeast(0.dp)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(ButtonSize)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                }
                IconButton(onClick = onToc, enabled = tocEnabled, modifier = Modifier.size(ButtonSize)) {
                    Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.toc_open))
                }
                BoxWithConstraints(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    val style = TextStyle(fontFamily = rememberFontFamily(fontId, italic = true), fontSize = 17.sp)
                    val measurer = rememberTextMeasurer()
                    val width = remember(title, style, measurer) { measurer.measure(title, style, maxLines = 1).size.width }
                    // There is one button more on the left: room for another on the right centres the
                    // title on the page. A title too long for that takes the room instead.
                    val centred = width <= constraints.maxWidth - with(LocalDensity.current) { ButtonSize.roundToPx() }
                    Text(
                        title,
                        modifier = Modifier.fillMaxWidth().padding(end = if (centred) ButtonSize else 0.dp),
                        style = style,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onSettings, modifier = Modifier.size(ButtonSize)) {
                    Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings_title))
                }
            }
            HorizontalDivider(color = colors.hairline)
        }
    }
}
