package com.hintreader.app.ui.about

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hintreader.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The installed version name ("0.6.0", "0.6.0-dev"), or null if the system cannot tell. */
@Composable
fun rememberAppVersion(): String? {
    val context = LocalContext.current
    return remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
    }
}

/** About (B-57): version, licence, source code and the open-source licences of what the app bundles. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit, onCredit: (Credit) -> Unit) {
    Scaffold(topBar = { BackBar(stringResource(R.string.about_title), onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            Column(Modifier.widthIn(max = 640.dp)) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 8.dp))
                rememberAppVersion()?.let {
                    Text(
                        stringResource(R.string.settings_version, it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(stringResource(R.string.about_description), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 20.dp))
                SectionTitle(R.string.about_source_code)
                Link(SOURCE_CODE_URL.removePrefix("https://"), SOURCE_CODE_URL)
                Text(
                    stringResource(R.string.about_copyright),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 16.dp),
                )
                SectionTitle(R.string.about_licences)
                Credit.entries.forEachIndexed { i, credit ->
                    if (i > 0) HorizontalDivider()
                    CreditRow(credit, onClick = { onCredit(credit) })
                }
                Spacer(Modifier.padding(bottom = 16.dp))
            }
        }
    }
}

/** A component's credit, its source and its full licence text, reflowed to the screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicenceScreen(credit: Credit, onBack: () -> Unit) {
    val context = LocalContext.current
    val paragraphs by produceState<List<String>?>(null, credit) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.assets.open(credit.asset).bufferedReader().use { reflowLicence(it.readText()) } }
                .getOrDefault(emptyList())
        }
    }
    Scaffold(topBar = { BackBar(stringResource(credit.licence), onBack) }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).testTag("licence-text"),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
        ) {
            item {
                Column(Modifier.widthIn(max = 640.dp).padding(bottom = 16.dp)) {
                    Text(stringResource(credit.title), style = MaterialTheme.typography.titleMedium)
                    credit.sourceUrl?.let { Link(it.removePrefix("https://").removeSuffix("/"), it) }
                }
            }
            items(paragraphs.orEmpty()) { paragraph ->
                Text(
                    paragraph,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.widthIn(max = 640.dp).padding(bottom = 12.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BackBar(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
        },
    )
}

@Composable
private fun SectionTitle(text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 28.dp, bottom = 4.dp),
    )
}

/** Opens [url] in the browser; nothing happens on a device without one. */
@Composable
private fun Link(label: String, url: String) {
    val uriHandler = LocalUriHandler.current
    Row(
        Modifier.fillMaxWidth().clickable { runCatching { uriHandler.openUri(url) } }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
        Icon(
            Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun CreditRow(credit: Credit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp).testTag("credit-${credit.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(credit.title), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(credit.licence),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
