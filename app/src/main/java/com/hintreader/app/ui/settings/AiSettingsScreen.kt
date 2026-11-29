package com.hintreader.app.ui.settings

import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hintreader.ai.AiEndpoint
import com.hintreader.ai.AiError
import com.hintreader.ai.AiResult
import com.hintreader.ai.BaseUrl
import com.hintreader.ai.ChatClient
import com.hintreader.ai.ChatMessage
import com.hintreader.ai.KnownServer
import com.hintreader.app.HintReaderApplication
import com.hintreader.app.R
import com.hintreader.app.settings.Settings
import com.hintreader.app.settings.isSetUp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AiCheck {
    data object Idle : AiCheck
    data object Running : AiCheck
    data class Answered(val text: String, val elapsedMs: Long) : AiCheck
    data class Failed(val error: AiError) : AiCheck
}

sealed interface ModelList {
    data object Idle : ModelList
    data object Loading : ModelList
    data class Loaded(val models: List<String>) : ModelList
    data class Failed(val error: AiError) : ModelList
}

class AiSettingsViewModel(
    private val settings: Settings,
    private val clientFor: (AiEndpoint) -> ChatClient = { ChatClient(it) },
) : ViewModel() {
    /** Null until the stored values are loaded; then edited here and saved on every change. */
    private val _endpoint = MutableStateFlow<AiEndpoint?>(null)
    val endpoint: StateFlow<AiEndpoint?> = _endpoint.asStateFlow()
    private val _check = MutableStateFlow<AiCheck>(AiCheck.Idle)
    val check: StateFlow<AiCheck> = _check.asStateFlow()
    private val _models = MutableStateFlow<ModelList>(ModelList.Idle)
    val models: StateFlow<ModelList> = _models.asStateFlow()
    private var job: Job? = null

    init {
        viewModelScope.launch { _endpoint.value = settings.ai.first() }
    }

    fun setBaseUrl(url: String) = edit({ it.copy(baseUrl = url) }) { settings.setAiBaseUrl(url) }
    fun setKey(key: String) = edit({ it.copy(apiKey = key) }) { settings.setAiKey(key) }
    fun setModel(model: String) = edit({ it.copy(model = model) }) { settings.setAiModel(model) }

    private fun edit(change: (AiEndpoint) -> AiEndpoint, save: suspend () -> Unit) {
        if (_endpoint.value == null) return
        _endpoint.update { it?.let(change) }
        _check.value = AiCheck.Idle
        viewModelScope.launch { save() }
    }

    /** Sends a one-word translation request: proves URL, key and model work together. */
    fun test() {
        val endpoint = _endpoint.value ?: return
        job?.cancel()
        _check.value = AiCheck.Running
        job = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { clientFor(endpoint).complete(TEST_PROMPT) }
            _check.value = when (result) {
                is AiResult.Success -> AiCheck.Answered(result.value, result.elapsedMs)
                is AiResult.Failure -> AiCheck.Failed(result.error)
            }
            Log.i(TAG, "Test request: ${result.describe()}")
        }
    }

    fun loadModels() {
        val endpoint = _endpoint.value ?: return
        _models.value = ModelList.Loading
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { clientFor(endpoint).listModels() }
            _models.value = when (result) {
                is AiResult.Success -> ModelList.Loaded(result.value)
                is AiResult.Failure -> ModelList.Failed(result.error)
            }
            Log.i(TAG, "Model list: ${result.describe()}")
        }
    }

    fun closeModels() {
        _models.value = ModelList.Idle
    }

    companion object {
        private const val TAG = "AiSettings"

        val TEST_PROMPT = listOf(
            ChatMessage(ChatMessage.Role.System, "You are a concise English–Russian dictionary."),
            ChatMessage(ChatMessage.Role.User, "Translate the English word \"hello\" into Russian. Answer with one word."),
        )

        /** For the log: status and timing only, never the key, the text or the server's message. */
        private fun AiResult<*>.describe(): String = when (this) {
            is AiResult.Success -> "ok in $elapsedMs ms"
            is AiResult.Failure -> "failed: ${error::class.simpleName}" + ((error as? AiError.Http)?.let { " ${it.status}" } ?: "")
        }

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as HintReaderApplication
                AiSettingsViewModel(app.container.settings)
            }
        }
    }
}

/** Settings → AI assistant (B-47): any server with the OpenAI-style API, the reader's own key. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSettingsScreen(onBack: () -> Unit, viewModel: AiSettingsViewModel = viewModel(factory = AiSettingsViewModel.Factory)) {
    val endpoint by viewModel.endpoint.collectAsStateWithLifecycle()
    val check by viewModel.check.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ai_title)) },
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
            val current = endpoint ?: return@Column // still loading
            val fieldModifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(top = 16.dp)
            Text(
                stringResource(R.string.ai_intro),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.widthIn(max = 640.dp).padding(top = 8.dp),
            )
            BaseUrlField(current.baseUrl, viewModel::setBaseUrl, fieldModifier)
            KeyField(current.apiKey, viewModel::setKey, fieldModifier)
            Row(fieldModifier, verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = current.model,
                    onValueChange = viewModel::setModel,
                    label = { Text(stringResource(R.string.ai_model)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.weight(1f).testTag("aiModel"),
                )
                Box(Modifier.padding(start = 8.dp).width(112.dp), contentAlignment = Alignment.Center) {
                    if (models == ModelList.Loading) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    } else {
                        TextButton(onClick = viewModel::loadModels, enabled = BaseUrl.normalize(current.baseUrl) != null) {
                            Text(stringResource(R.string.ai_choose_model))
                        }
                    }
                }
            }
            (models as? ModelList.Failed)?.let {
                val text = if (it.error is AiError.NotFound) stringResource(R.string.ai_no_model_list) else aiErrorText(it.error)
                Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp))
            }
            Row(Modifier.padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = viewModel::test, enabled = current.isSetUp && check != AiCheck.Running, modifier = Modifier.testTag("aiTest")) {
                    Text(stringResource(R.string.ai_test))
                }
                if (check == AiCheck.Running) CircularProgressIndicator(Modifier.padding(start = 16.dp).size(24.dp), strokeWidth = 2.dp)
            }
            when (val c = check) {
                is AiCheck.Answered -> Text(
                    stringResource(R.string.ai_test_ok, c.elapsedMs / 1000.0, c.text.take(200)),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp).widthIn(max = 640.dp).testTag("aiTestResult"),
                )
                is AiCheck.Failed -> Text(
                    aiErrorText(c.error),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp).widthIn(max = 640.dp).testTag("aiTestResult"),
                )
                else -> {}
            }
            Text(
                stringResource(R.string.ai_privacy),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 24.dp, bottom = 16.dp).widthIn(max = 640.dp),
            )
        }
    }
    (models as? ModelList.Loaded)?.let { loaded ->
        ModelDialog(loaded.models, onPick = { viewModel.setModel(it); viewModel.closeModels() }, onDismiss = viewModel::closeModels)
    }
}

@Composable
private fun BaseUrlField(value: String, onChange: (String) -> Unit, modifier: Modifier) {
    var menu by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text(stringResource(R.string.ai_base_url)) },
            placeholder = { Text("https://…/v1") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            trailingIcon = {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Default.ArrowDropDown, contentDescription = stringResource(R.string.ai_known_servers))
                }
            },
            isError = value.isNotBlank() && BaseUrl.normalize(value) == null,
            supportingText = when {
                value.isNotBlank() && BaseUrl.normalize(value) == null -> { { Text(stringResource(R.string.ai_url_invalid)) } }
                BaseUrl.isUnencrypted(value) -> { { Text(stringResource(R.string.ai_url_unencrypted)) } }
                else -> null
            },
            modifier = Modifier.fillMaxWidth().testTag("aiBaseUrl"),
        )
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            for (server in KnownServer.ALL) {
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(server.name)
                            Text(server.baseUrl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    onClick = { onChange(server.baseUrl); menu = false },
                )
            }
        }
    }
}

@Composable
private fun KeyField(value: String, onChange: (String) -> Unit, modifier: Modifier) {
    var visible by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.trim()) },
        label = { Text(stringResource(R.string.ai_key)) },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = stringResource(if (visible) R.string.ai_key_hide else R.string.ai_key_show),
                )
            }
        },
        supportingText = { Text(stringResource(R.string.ai_key_hint)) },
        modifier = modifier.testTag("aiKey"),
    )
}

/** The server's models, with a filter: some list hundreds. */
@Composable
private fun ModelDialog(models: List<String>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var filter by rememberSaveable { mutableStateOf("") }
    val shown = models.filter { it.contains(filter.trim(), ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ai_choose_model_title)) },
        text = {
            Column {
                if (models.size > 8) {
                    OutlinedTextField(
                        value = filter,
                        onValueChange = { filter = it },
                        placeholder = { Text(stringResource(R.string.ai_filter_models)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    )
                }
                if (shown.isEmpty()) Text(stringResource(R.string.ai_no_models))
                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(shown) { model ->
                        Text(model, Modifier.fillMaxWidth().clickable { onPick(model) }.padding(vertical = 12.dp))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** What went wrong, for the reader; the server's own message is added when it sent one. */
@Composable
fun aiErrorText(error: AiError): String {
    val (text, detail) = when (error) {
        AiError.InvalidUrl -> stringResource(R.string.ai_error_url) to null
        is AiError.Unauthorized -> stringResource(R.string.ai_error_key) to error.message
        is AiError.RateLimited -> (
            if (error.retryAfterSeconds != null) stringResource(R.string.ai_error_limit_retry, error.retryAfterSeconds!!)
            else stringResource(R.string.ai_error_limit)
            ) to error.message
        is AiError.NotFound -> stringResource(R.string.ai_error_not_found) to error.message
        is AiError.Http -> stringResource(R.string.ai_error_http, error.status) to error.message
        is AiError.Network -> stringResource(R.string.ai_error_network) to null
        AiError.Timeout -> stringResource(R.string.ai_error_timeout) to null
        is AiError.BadResponse -> stringResource(R.string.ai_error_bad_response) to error.message
    }
    return if (detail.isNullOrBlank()) text else "$text\n${detail.take(300)}"
}
