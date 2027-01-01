package com.fynks.tools

import com.fynks.tools.ui.ToolsDimens

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.fynks.tools.R

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.fynks.tools.core.LinkDraft
import com.fynks.tools.core.ThemeMode
import com.fynks.tools.data.SettingsStore
import com.fynks.tools.data.HtmlLinkImporter
import com.fynks.tools.data.HtmlShareIntents
import com.fynks.tools.data.LinkSaver
import com.fynks.tools.ui.LocalToolsPalette
import com.fynks.tools.ui.ToolsTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Confirmation step for HTML file shares/opens.
 *
 * Unlike a single shared link (saved headlessly by [ShareActivity]), an
 * HTML file may carry hundreds of links, so Tools asks first: the file is
 * read and its links counted, then a dialog offers to save them. Declining
 * (Cancel, back, or tapping outside) finishes this activity and returns to
 * the app the file was shared from, saving nothing. Accepting hands the
 * drafts to [LinkSaver.importInBackground], which stores the new links and
 * fetches their titles in parallel in the background; a toast
 * summarises the result.
 *
 * Its empty taskAffinity + singleInstance launch mode keep MainActivity's
 * task untouched, and the transparent theme means there is no flash while
 * the file is being read.
 */
class HtmlImportActivity : ComponentActivity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var started = false
    private var drafts: List<LinkDraft> by mutableStateOf<List<LinkDraft>>(emptyList())
    private var fileLabel by mutableStateOf("")
    private var ready by mutableStateOf(false)
    private var saving by mutableStateOf(false)
    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scope.launch {
            themeMode = SettingsStore(applicationContext).settings.first().themeMode
        }
        setContent {
            ToolsTheme(themeMode) {
                if (ready) {
                    SaveLinksDialog(
                        fileLabel = fileLabel,
                        linkCount = drafts.size,
                        saving = saving,
                        onConfirm = { saveLinks() },
                        onDismiss = { if (!saving) finish() }
                    )
                } else {
                    // File is still being read; the window stays transparent.
                    Box(Modifier.fillMaxSize().background(Color.Transparent))
                }
            }
        }
        if (!started) {
            started = true
            loadDrafts()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (saving) return
        setIntent(intent)
        ready = false
        drafts = emptyList()
        fileLabel = ""
        loadDrafts()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun loadDrafts() {
        val uris = HtmlShareIntents.streamUris(intent)
        if (uris.isEmpty()) {
            finish()
            return
        }
        val importer = HtmlLinkImporter(applicationContext)
        scope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) {
                    val names = uris.map { importer.displayName(it) }
                    val label = if (names.size == 1) {
                        names.first()
                    } else {
                        "${names.first()} +${names.size - 1} more"
                    }
                    label to importer.readDrafts(uris)
                }
                if (loaded.second.isEmpty()) {
                    toast(getString(R.string.share_html_no_links))
                    finish()
                    return@launch
                }
                fileLabel = loaded.first
                drafts = loaded.second
                ready = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                toast(getString(R.string.share_html_unreadable))
                finish()
            }
        }
    }

    private fun saveLinks() {
        if (saving || drafts.isEmpty()) return
        saving = true
        LinkSaver.getInstance(applicationContext).importInBackground(drafts) { outcome ->
            toast(outcome.describe())
            finish()
        }
    }

    private fun toast(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
    }
}

/** The accept/decline prompt. Declining anywhere closes the app. */
@Composable
private fun SaveLinksDialog(
    fileLabel: String,
    linkCount: Int,
    saving: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalToolsPalette.current
    val countLabel = pluralStringResource(R.plurals.import_count, linkCount, linkCount)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.background,
        shape = ToolsDimens.dialogShape,
        title = {
            Text(
                text = stringResource(R.string.import_dialog_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = palette.onBackground)
            )
        },
        text = {
            Text(
                text = "$fileLabel\n\n" + stringResource(R.string.import_dialog_body, countLabel),
                style = MaterialTheme.typography.labelMedium.copy(color = palette.secondary)
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !saving) {
                Text(
                    if (saving) stringResource(R.string.import_dialog_saving) else stringResource(R.string.import_dialog_save),
                    color = palette.onBackground
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) {
                Text(stringResource(R.string.cancel), color = palette.secondary)
            }
        }
    )
}
