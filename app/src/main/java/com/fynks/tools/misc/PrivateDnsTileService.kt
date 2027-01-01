package com.fynks.tools.misc

import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.fynks.tools.R
import com.fynks.tools.core.PrivateDnsConfig
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Quick Settings tile for Misc's Private DNS switch. Tap toggles Private
 * DNS (root writes the setting, exactly as from the Misc tab).
 *
 * The tap runs the same root check as everything else by simply trying:
 * on a device without root the su call fails fast, the tile explains
 * that root is needed, and no prompt is left hanging. The tile never
 * checks root merely by being shown, so pulling down the shade can
 * never surprise the user with a root-manager dialog.
 */
class PrivateDnsTileService : TileService() {

    private val main = Handler(Looper.getMainLooper())

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (!BUSY.compareAndSet(false, true)) return
        WORKER.execute {
            val success = try {
                val controller = PrivateDnsController(this)
                controller.setEnabled(!controller.readState().isOn)
            } catch (_: Exception) {
                false
            } finally {
                BUSY.set(false)
            }
            main.post {
                if (!success) {
                    Toast.makeText(this, R.string.private_dns_tile_root_needed, Toast.LENGTH_SHORT).show()
                }
                refreshTile()
            }
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val state = PrivateDnsController(this).readState()
        tile.label = getString(R.string.tile_private_dns_label)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_private_dns)
        tile.state = if (state.isOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        // Subtitle needs API 29, the richer state description API 30; the
        // label and active/inactive shading carry the state on older ones.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(
                if (state.isOn) R.string.misc_on else R.string.misc_off
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            tile.stateDescription = when {
                !state.isOn -> getString(R.string.misc_off)
                state.mode == PrivateDnsConfig.MODE_HOSTNAME && !state.specifier.isNullOrBlank() ->
                    getString(R.string.private_dns_mode_hostname, state.specifier.orEmpty())
                else -> getString(R.string.private_dns_mode_opportunistic)
            }
        }
        tile.updateTile()
    }

    private companion object {
        val WORKER: ExecutorService = Executors.newSingleThreadExecutor()
        val BUSY = AtomicBoolean(false)
    }
}
