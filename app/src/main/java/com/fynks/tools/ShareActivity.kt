package com.fynks.tools

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.fynks.tools.core.SaveResult
import com.fynks.tools.core.ShareRouter
import com.fynks.tools.data.HtmlShareIntents
import com.fynks.tools.data.LinkSaver

/**
 * Headless share entry point for single-item text shares.
 *
 * Shared links are persisted by [LinkSaver] without ever showing Tools' UI:
 * the activity finishes in onCreate, and the sharing app stays in the
 * foreground. Documents (Markdown text or files) are forwarded to
 * [MainActivity], which opens the reader as before.
 *
 * Its empty taskAffinity + singleInstance launch mode keep MainActivity's
 * back stack out of the foreground even when Tools is already open, and the
 * transparent theme prevents any window flash.
 */
class ShareActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val incoming = intent
        val text = incoming.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim()
        val title = incoming.getCharSequenceExtra(Intent.EXTRA_TITLE)?.toString()
            ?: incoming.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString()
        val draft = ShareRouter.draftFromShare(text, title)

        if (draft != null) {
            LinkSaver.getInstance(applicationContext).saveInBackground(draft) { result ->
                toast(messageFor(result))
            }
            finish()
            return
        }

        // An HTML file that arrived as a text/plain (or */*) stream is a
        // link import, not a document: let HtmlImportActivity ask first.
        val htmlUri = HtmlShareIntents.streamUris(incoming)
            .firstOrNull { HtmlShareIntents.isHtmlFile(incoming, it) }
        val target = if (htmlUri != null) HtmlImportActivity::class.java else MainActivity::class.java
        val forward = Intent(incoming).setClass(this, target)
        forward.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        startActivity(forward)
        finish()
    }

    private fun messageFor(result: SaveResult): String = with(applicationContext) {
        when (result) {
            SaveResult.SAVED -> getString(R.string.share_link_saved)
            SaveResult.DUPLICATE -> getString(R.string.share_link_duplicate)
            SaveResult.INVALID -> getString(R.string.share_link_invalid)
            SaveResult.ERROR -> getString(R.string.share_link_error)
        }
    }

    private fun toast(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
    }
}
