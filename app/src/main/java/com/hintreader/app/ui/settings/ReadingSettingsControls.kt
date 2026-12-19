package com.hintreader.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hintreader.app.R
import com.hintreader.app.reader.layout.ReaderFonts
import com.hintreader.app.settings.FontIds
import com.hintreader.app.settings.FontSizes
import com.hintreader.app.settings.TextSettings
import com.hintreader.app.settings.ThemeMode

/** Display name of a reading font. */
@Composable
fun fontName(id: String): String = when (id) {
    FontIds.SANS -> stringResource(R.string.font_sans)
    FontIds.LITERATA -> "Literata"
    FontIds.PT_SERIF -> "PT Serif"
    else -> stringResource(R.string.font_serif)
}

/** Compose font family drawing a reading font (its regular or italic face). */
@Composable
fun rememberFontFamily(id: String, italic: Boolean = false): FontFamily =
    remember(id, italic) { FontFamily(androidx.compose.ui.text.font.Typeface(ReaderFonts.faces(id).get(bold = false, italic = italic))) }

/**
 * Font size, font and colour theme — shared by the reader's settings sheet and the Settings
 * screen (M2 T6a). Every change is applied at once by the caller.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadingSettingsControls(
    text: TextSettings,
    theme: ThemeMode,
    onFontSize: (Int) -> Unit,
    onFont: (String) -> Unit,
    onTheme: (ThemeMode) -> Unit,
) {
    Column {
        SettingLabel(stringResource(R.string.settings_font_size))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { onFontSize(FontSizes.smaller(text.fontSizeSp)) }, enabled = text.fontSizeSp > FontSizes.STEPS.first()) {
                Text("A", fontSize = 14.sp)
            }
            Text(
                text.fontSizeSp.toString(),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(64.dp),
            )
            OutlinedButton(onClick = { onFontSize(FontSizes.larger(text.fontSizeSp)) }, enabled = text.fontSizeSp < FontSizes.STEPS.last()) {
                Text("A", fontSize = 22.sp)
            }
        }

        SettingLabel(stringResource(R.string.settings_font))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (id in FontIds.BUILT_IN) {
                FilterChip(
                    selected = text.fontId == id,
                    onClick = { onFont(id) },
                    label = { Text(fontName(id), fontFamily = rememberFontFamily(id), fontSize = 17.sp) },
                )
            }
        }

        SettingLabel(stringResource(R.string.settings_theme))
        val options = listOf(
            ThemeMode.Light to R.string.theme_light,
            ThemeMode.Dark to R.string.theme_dark,
            ThemeMode.System to R.string.theme_system,
        )
        SingleChoiceSegmentedButtonRow(Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
            options.forEachIndexed { index, (mode, label) ->
                SegmentedButton(
                    selected = theme == mode,
                    onClick = { onTheme(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                ) { Text(stringResource(label)) }
            }
        }
        Spacer(Modifier.padding(bottom = 4.dp))
    }
}

@Composable
internal fun SettingLabel(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
}
