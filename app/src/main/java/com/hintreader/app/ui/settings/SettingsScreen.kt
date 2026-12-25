package com.hintreader.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hintreader.ai.AiEndpoint
import com.hintreader.app.HintReaderApplication
import com.hintreader.app.R
import com.hintreader.app.data.LookupDao
import com.hintreader.app.settings.Settings
import com.hintreader.app.settings.TextSettings
import com.hintreader.app.settings.ThemeMode
import com.hintreader.app.settings.isSetUp
import com.hintreader.app.ui.about.rememberAppVersion
import com.hintreader.app.ui.reader.readerColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val settings: Settings, lookups: LookupDao) : ViewModel() {
    val historyCount: StateFlow<Int?> = lookups.observeCount().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val ai: StateFlow<AiEndpoint?> = settings.ai.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val theme: StateFlow<ThemeMode?> = settings.theme.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val text: StateFlow<TextSettings?> = settings.text.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _brightness = MutableStateFlow<Float?>(null)
    /** Brightness level of the reader; null: the device's. Shown at once, stored by [saveBrightness]. */
    val brightness: StateFlow<Float?> = _brightness.asStateFlow()

    init {
        viewModelScope.launch { _brightness.value = settings.brightness.first() }
    }

    fun showBrightness(level: Float?) {
        _brightness.value = level
    }

    /** At the end of a change: not for every step of a drag. */
    fun saveBrightness() {
        viewModelScope.launch { settings.setBrightness(_brightness.value) }
    }

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { settings.setTheme(mode) }
    }

    fun setFontSize(sp: Int) {
        viewModelScope.launch { settings.setFontSize(sp) }
    }

    fun setFont(id: String) {
        viewModelScope.launch { settings.setFont(id) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as HintReaderApplication
                SettingsViewModel(app.container.settings, app.container.database.lookups())
            }
        }
    }
}

/** Settings (B-12, B-14). Changes apply at once to the whole app and are kept across restarts. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onAbout: () -> Unit, onAi: () -> Unit, onHistory: () -> Unit, viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)) {
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val text by viewModel.text.collectAsStateWithLifecycle()
    val ai by viewModel.ai.collectAsStateWithLifecycle()
    val historyCount by viewModel.historyCount.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            Text(
                stringResource(R.string.settings_reading),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 12.dp),
            )
            val currentTheme = theme ?: return@Column // still loading
            val currentText = text ?: return@Column
            ReadingSettingsControls(currentText, currentTheme, viewModel::setFontSize, viewModel::setFont, viewModel::setTheme)
            Text(
                stringResource(R.string.theme_system_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Preview(currentText)
            NavigationRow(
                stringResource(R.string.settings_history),
                historyCount?.let { pluralStringResource(R.plurals.settings_history_count, it, it) },
                onHistory,
                Modifier.padding(top = 24.dp),
            )
            NavigationRow(
                stringResource(R.string.settings_ai),
                ai?.let { if (it.isSetUp) stringResource(R.string.settings_ai_on, it.host(), it.model) else stringResource(R.string.settings_ai_off) },
                onAi,
            )
            NavigationRow(
                stringResource(R.string.settings_about),
                rememberAppVersion()?.let { stringResource(R.string.settings_version, it) },
                onAbout,
                Modifier.padding(bottom = 8.dp),
            )
        }
    }
}

private fun AiEndpoint.host(): String = runCatching { java.net.URI(baseUrl.trim()).host }.getOrNull() ?: baseUrl

/** A row that opens another screen: title, the current value under it, "›". */
@Composable
private fun NavigationRow(title: String, subtitle: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.widthIn(max = 640.dp).fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A sample paragraph in the reading colours, font and size. */
@Composable
private fun Preview(text: TextSettings) {
    val colors = readerColors()
    Surface(
        color = colors.background,
        contentColor = colors.text,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, colors.hairline),
        modifier = Modifier.padding(top = 24.dp).widthIn(max = 640.dp).fillMaxWidth(),
    ) {
        Text(
            stringResource(R.string.settings_preview_text),
            fontFamily = rememberFontFamily(text.fontId),
            fontSize = text.fontSizeSp.sp,
            lineHeight = 1.35.em,
            textAlign = TextAlign.Justify,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        )
    }
}
