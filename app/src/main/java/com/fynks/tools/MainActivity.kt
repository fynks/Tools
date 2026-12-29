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
import com.fynks.tools.core.ShareDestination
import com.fynks.tools.core.ShareRouter
import com.fynks.tools.ui.KeyboardViewModel
import com.fynks.tools.ui.LinksViewModel
import com.fynks.tools.ui.ReaderViewModel
import com.fynks.tools.ui.ToolsApp
import com.fynks.tools.ui.ToolsViewModel

/**
 * Single-activity app. The activity hosts the Compose UI and routes every
 * incoming intent to the right tool:
 *
 * - a shared/opened Markdown file (stream, VIEW) → reader, Read tab
 * - shared text → [ShareRouter] decides document vs saved link
 * - an explicit tab extra (`tab` = read|links|keyboard) → that tab
 *
 * Rotation, dark-mode flips and HyperOS background kills don't lose state:
 * documents, links and reading settings all live in ViewModels.
 */
class MainActivity : ComponentActivity() {

    private val readerViewModel: ReaderViewModel by viewModels()
    private val linksViewModel: LinksViewModel by viewModels()
    private val keyboardViewModel: KeyboardViewModel by viewModels()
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
                keyboardViewModel = keyboardViewModel,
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
                readerViewModel.onIntent(intent)
                toolsViewModel.openTabByName("read")
            }
            Intent.ACTION_VIEW -> handleView(intent)
            else -> Unit
        }
    }

    private fun handleSend(intent: Intent) {
        if (streamUri(intent) != null) {
            // A shared file is always a document.
            readerViewModel.onIntent(intent)
            toolsViewModel.openTabByName("read")
            return
        }
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim()
        if (text.isNullOrEmpty()) return
        when (ShareRouter.classify(text)) {
            ShareDestination.READER_URL -> {
                readerViewModel.openUrl(text)
                toolsViewModel.openTabByName("read")
            }
            ShareDestination.READER_TEXT -> {
                readerViewModel.openSharedText(text)
                toolsViewModel.openTabByName("read")
            }
            ShareDestination.LINK -> {
                linksViewModel.onIntent(intent)
                toolsViewModel.openTabByName("links")
            }
        }
    }

    private fun handleView(intent: Intent) {
        val data = intent.data
        val scheme = data?.scheme?.lowercase()
        if (scheme == "http" || scheme == "https") {
            val url = data.toString()
            if (ShareRouter.isMarkdownUrl(url)) {
                readerViewModel.openUrl(url)
                toolsViewModel.openTabByName("read")
            } else {
                linksViewModel.onIntent(intent)
                toolsViewModel.openTabByName("links")
            }
            return
        }
        if (scheme == "content" || scheme == "file") {
            readerViewModel.onIntent(intent)
            toolsViewModel.openTabByName("read")
        }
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
