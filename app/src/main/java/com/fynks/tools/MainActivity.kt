package com.fynks.tools

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.fynks.tools.core.ShareRouter
import com.fynks.tools.data.HtmlShareIntents
import com.fynks.tools.data.LinkSaver
import com.fynks.tools.ui.MiscViewModel
import com.fynks.tools.ui.LinksViewModel
import com.fynks.tools.ui.ReaderViewModel
import com.fynks.tools.ui.ToolsApp
import com.fynks.tools.ui.ToolsViewModel

/**
 * Single-activity app. The activity hosts the Compose UI and routes every
 * incoming intent to the right tool:
 *
 * - a shared/opened Markdown file (stream, VIEW) → reader, Read tab
 * - a shared/opened HTML file → [HtmlImportActivity] asks, then Links
 * - shared document text → reader, Read tab
 * - shared/opened links → saved by [LinkSaver] without showing this activity
 *   (normally via [ShareActivity]; handled here too for explicit intents)
 * - an explicit tab extra (`tab` = read|links|misc, plus the legacy
 *   `keyboard` alias) → that tab
 *
 * Rotation, dark-mode flips and HyperOS background kills don't lose state:
 * documents, links and reading settings all live in ViewModels.
 */
class MainActivity : ComponentActivity() {

    private val readerViewModel: ReaderViewModel by viewModels()
    private val linksViewModel: LinksViewModel by viewModels()
    private val miscViewModel: MiscViewModel by viewModels()
    private val toolsViewModel: ToolsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // Backwards-compatible edge-to-edge (enforced by the platform on
        // Android 15 / targetSdk 35; this call covers older releases).
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            handleIntent(intent)
        }
        setContent {
            ToolsApp(
                readerViewModel = readerViewModel,
                linksViewModel = linksViewModel,
                miscViewModel = miscViewModel,
                toolsViewModel = toolsViewModel
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return

        val requestedTab = intent.getStringExtra(EXTRA_TAB) ?: intent.getStringExtra("tab")
        if (requestedTab != null) {
            toolsViewModel.openTabByName(requestedTab)
        }

        when (intent.action) {
            Intent.ACTION_SEND -> handleSend(intent)
            Intent.ACTION_SEND_MULTIPLE -> {
                if (htmlStream(intent)) {
                    openHtmlImport(intent)
                } else {
                    readerViewModel.onIntent(intent)
                    toolsViewModel.openTabByName("read")
                }
            }
            Intent.ACTION_VIEW -> handleView(intent)
            else -> Unit
        }
    }

    private fun handleSend(intent: Intent) {
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim()
        val title = intent.getCharSequenceExtra(Intent.EXTRA_TITLE)?.toString()
            ?: intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString()
        // Browsers (e.g. Chrome) attach a preview thumbnail URI in clipData
        // for the Android Sharesheet alongside EXTRA_TEXT when sharing a link.
        // Classify link text before checking stream/clipData URIs.
        val draft = ShareRouter.draftFromShare(text, title)
        if (draft != null) {
            // ShareActivity normally handles link shares headlessly; keep the
            // same behaviour if one arrives here through an explicit intent.
            LinkSaver.getInstance(applicationContext).saveInBackground(draft)
            finish()
            return
        }
        if (htmlStream(intent)) {
            // An HTML file is a link import, never a document.
            openHtmlImport(intent)
            return
        }
        if (streamUri(intent) != null) {
            // A shared file is always a document.
            readerViewModel.onIntent(intent)
            toolsViewModel.openTabByName("read")
            return
        }
        if (text.isNullOrEmpty()) return
        readerViewModel.openSharedText(text)
        toolsViewModel.openTabByName("read")
    }

    private fun handleView(intent: Intent) {
        val data = intent.data
        val scheme = data?.scheme?.lowercase()
        if (scheme == "http" || scheme == "https") {
            // URLs always go to Links. The reader only opens local files.
            val draft = ShareRouter.draftFromShare(data.toString())
            if (draft != null) {
                LinkSaver.getInstance(applicationContext).saveInBackground(draft)
                finish()
            }
            return
        }
        if (scheme == "content" || scheme == "file") {
            if (htmlStream(intent)) {
                openHtmlImport(intent)
                return
            }
            readerViewModel.onIntent(intent)
            toolsViewModel.openTabByName("read")
        }
    }

    /** True when this intent carries an HTML file as its stream/data Uri. */
    private fun htmlStream(intent: Intent): Boolean =
        HtmlShareIntents.streamUris(intent).any { HtmlShareIntents.isHtmlFile(intent, it) }

    private fun openHtmlImport(intent: Intent) {
        val forward = Intent(intent).setClass(this, HtmlImportActivity::class.java)
        forward.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        startActivity(forward)
    }

    @Suppress("DEPRECATION")
    private fun streamUri(intent: Intent): Uri? {
        val fromExtra = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
        }
        if (fromExtra != null) return fromExtra
        val clip = intent.clipData ?: return null
        if (clip.itemCount <= 0) return null
        return runCatching { clip.getItemAt(0).uri }.getOrNull()
    }

    private companion object {
        const val EXTRA_TAB = "com.fynks.tools.extra.TAB"
    }
}
