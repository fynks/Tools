package com.fynks.tools.keyboard

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.fynks.tools.R
import com.fynks.tools.core.ImeIds
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Quick Settings tile that flips between this device's two keyboards in one
 * tap. Ported from HyperOS-Keyboard-Picker.
 *
 * The switch needs root because Android no longer lets a normal app change
 * the input method through public API. When root is unavailable, or either
 * keyboard is disabled, the tile falls back to launching [PickerActivity],
 * which opens the native chooser, the same root-free path the Keyboard tab
 * uses. Long-pressing the tile opens the chooser directly (the
 * QS_TILE_PREFERENCES intent-filter on [PickerActivity]).
 *
 * Do not call the input method API from here: the tile exists to flip or to
 * launch the activity, which is the only place the chooser lifecycle lives.
 */
class PickerTileService : TileService() {

    private val main = Handler(Looper.getMainLooper())

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (!FLIPPING.compareAndSet(false, true)) return
        WORKER.execute {
            val result = try {
                KeyboardFlip(this).flip()
            } finally {
                FLIPPING.set(false)
            }
            main.post {
                if (result == KeyboardFlip.Result.SWITCHED) {
                    refreshTile()
                } else {
                    Toast.makeText(this, R.string.tile_fallback_toast, Toast.LENGTH_SHORT).show()
                    openChooser()
                }
            }
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val current = KeyboardFlip(this).currentId()
        val label = ImeIds.labelFor(current)
        tile.label = label ?: getString(R.string.tile_label)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_keyboard)
        tile.state = if (ImeIds.SWIFTKEY_ID == current) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        val other = ImeIds.otherLabel(current)
        // setStateDescription is API 30+; the tile label above still
        // communicates the current keyboard on older releases.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            tile.stateDescription = if (other == null) {
                getString(R.string.tile_state_open_chooser)
            } else {
                getString(R.string.tile_state_switch_to, other)
            }
        }
        tile.updateTile()
    }

    // The pre-API-34 branch uses the Intent overload deprecated in API 34;
    // that is the only overload available below 34, hence the suppression.
    @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openChooser() {
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            // The Intent overload of startActivityAndCollapse is deprecated as of API 34.
            val openPicker = PendingIntent.getActivity(
                this,
                0,
                Intent(this, PickerActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            startActivityAndCollapse(openPicker)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(Intent(this, PickerActivity::class.java))
        }
    }

    private companion object {
        val WORKER: ExecutorService = Executors.newSingleThreadExecutor()
        val FLIPPING = AtomicBoolean(false)
    }
}
