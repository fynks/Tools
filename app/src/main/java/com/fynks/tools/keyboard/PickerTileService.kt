package com.fynks.tools.keyboard

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.fynks.tools.R
import com.fynks.tools.core.ImeIds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Quick Settings tile that flips between this device's two keyboards in one
 * tap. Ported from HyperOS-Keyboard-Picker.
 *
 * The switch needs root because Android no longer lets a normal app change
 * the input method through public API. When root is unavailable, or either
 * keyboard is disabled, the tile falls back to launching [PickerActivity],
 * which opens the native chooser, the same root-free path the Misc tab
 * uses. Long-pressing the tile opens the chooser too, routed through
 * [com.fynks.tools.quicksettings.TilePreferencesActivity].
 *
 * Do not call the input method API from here: the tile exists to flip or to
 * launch the activity, which is the only place the chooser lifecycle lives.
 */
class PickerTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var flipJob: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (flipJob?.isActive == true) return
        flipJob = scope.launch {
            // The su call blocks, so the flip runs off the main thread.
            val result = withContext(Dispatchers.IO) {
                runCatching { KeyboardFlip(this@PickerTileService).flip() }.getOrNull()
            }
            if (result == KeyboardFlip.Result.SWITCHED) {
                refreshTile()
            } else {
                Toast.makeText(this@PickerTileService, R.string.tile_fallback_toast, Toast.LENGTH_SHORT).show()
                openChooser()
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val current = KeyboardFlip(this).currentId()
        val label = ImeIds.labelFor(current)
        tile.label = label ?: getString(R.string.tile_label)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_keyboard)
        tile.state = if (ImeIds.SWIFTKEY_ID == current) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        val other = ImeIds.otherLabel(current)
        tile.stateDescription = if (other == null) {
            getString(R.string.tile_state_open_chooser)
        } else {
            getString(R.string.tile_state_switch_to, other)
        }
        tile.updateTile()
    }

    private fun openChooser() {
        // The Intent overload of startActivityAndCollapse is deprecated as of
        // API 34; minSdk is 34, so the PendingIntent form is always available.
        val openPicker = PendingIntent.getActivity(
            this,
            0,
            Intent(this, PickerActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        startActivityAndCollapse(openPicker)
    }
}
