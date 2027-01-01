package com.fynks.tools.quicksettings

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import com.fynks.tools.keyboard.PickerActivity
import com.fynks.tools.misc.PrivateDnsTileService

/**
 * The one long-press target for all of Tools' Quick Settings tiles.
 *
 * Android resolves a tile's long press by package, not by tile: it starts the
 * first activity in the app that declares QS_TILE_PREFERENCES. Both tiles
 * share this app, so only one activity can carry that filter. Android does
 * pass the pressed tile's ComponentName in EXTRA_COMPONENT_NAME, and this
 * activity routes on it:
 *  - Private DNS tile: the system Private DNS settings page.
 *  - Keyboard tile (and anything unknown): the keyboard switcher.
 *
 * It has no UI. It starts the destination and finishes at once.
 */
class TilePreferencesActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tile = intent.getParcelableExtra(Intent.EXTRA_COMPONENT_NAME, ComponentName::class.java)
        when (tile?.className) {
            PrivateDnsTileService::class.java.name -> openPrivateDnsSettings()
            else -> startActivity(Intent(this, PickerActivity::class.java))
        }
        finish()
    }

    private fun openPrivateDnsSettings() {
        val destinations = listOf(
            // The Private DNS page has no public SDK constant; this is the
            // action the system Settings app registers for it.
            Intent(PRIVATE_DNS_SETTINGS),
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in destinations) {
            try {
                startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
                // Try the next, broader settings page.
            }
        }
    }
}

private const val PRIVATE_DNS_SETTINGS = "android.settings.PRIVATE_DNS_SETTINGS"
