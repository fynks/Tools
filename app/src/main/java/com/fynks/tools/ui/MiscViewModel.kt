package com.fynks.tools.ui

import android.app.Application
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fynks.tools.R
import com.fynks.tools.core.DebuggingConfig
import com.fynks.tools.core.ImeIds
import com.fynks.tools.core.PrivateDnsConfig
import com.fynks.tools.keyboard.KeyboardFlip
import com.fynks.tools.misc.PrivateDnsController
import com.fynks.tools.misc.RootShell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Whether Misc's one-time root check has answered, and how. */
enum class RootAvailability {
    CHECKING, AVAILABLE, UNAVAILABLE
}

/**
 * Everything the Misc tab shows, in one snapshot: the root gating state,
 * the keyboard switcher (formerly the Keyboard tab), Private DNS and the
 * debugging switches. [rootAvailable] is the gate the UI keys off:
 * switches Android only lets root write stay disabled until it is true.
 */
data class MiscUiState(
    val root: RootAvailability = RootAvailability.CHECKING,
    val currentKeyboardId: String? = null,
    val currentKeyboardLabel: String? = null,
    val swiftKeyEnabled: Boolean = false,
    val gboardEnabled: Boolean = false,
    val flipInProgress: Boolean = false,
    val privateDnsMode: String? = null,
    val privateDnsSpecifier: String? = null,
    val privateDnsBusy: Boolean = false,
    val usbDebugging: Boolean = false,
    val wirelessDebugging: Boolean = false,
    val usbDebuggingSecurity: Boolean = false,
    val wirelessDebuggingSupported: Boolean =
        Build.VERSION.SDK_INT >= DebuggingConfig.WIRELESS_DEBUGGING_MIN_API,
    val hyperOs: Boolean = DebuggingConfig.isHyperOs(
        Build.MANUFACTURER, Build.BRAND, Build.FINGERPRINT
    ),
    val debuggingBusyKey: String? = null
) {
    val rootAvailable: Boolean get() = root == RootAvailability.AVAILABLE

    /** Label of the keyboard a flip would switch to, when known. */
    val flipTargetLabel: String? get() = ImeIds.otherLabel(currentKeyboardId)

    val privateDnsOn: Boolean get() = PrivateDnsConfig.isOn(privateDnsMode)
}

/**
 * Owns Misc's state. The keyboard chooser needs no root and stays usable
 * whatever this reports; everything it cannot do without root (the flip,
 * Private DNS, the debugging switches) runs through [RootShell] here and
 * is only offered once the root check has passed.
 *
 * The check runs once, when this ViewModel is created: it is the moment
 * a root manager's prompt is answered, and re-asking on every resume
 * would nag. [checkRoot] with force is the manual "check again" path.
 * Tiles deliberately do not reuse this cached answer — a tile tap is an
 * explicit action, so it simply tries (and prompts, or fails fast).
 */
class MiscViewModel(application: Application) : AndroidViewModel(application) {

    private val flipper = KeyboardFlip(application)
    private val privateDns = PrivateDnsController(application)

    private val _uiState = MutableStateFlow(MiscUiState())
    val uiState: StateFlow<MiscUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var rootCheckStarted = false

    init {
        refresh()
        checkRoot()
    }

    /** Re-reads every displayed setting. Cheap; call on resume. */
    fun refresh() {
        viewModelScope.launch {
            val snapshot = withContext(Dispatchers.IO) {
                readSnapshot(rootAvailable = _uiState.value.rootAvailable)
            }
            val current = _uiState.value
            _uiState.value = snapshot.copy(
                root = current.root,
                flipInProgress = current.flipInProgress,
                privateDnsBusy = current.privateDnsBusy,
                debuggingBusyKey = current.debuggingBusyKey
            )
        }
    }

    /** Runs the one-time root check off the main thread. */
    fun checkRoot(force: Boolean = false) {
        if (rootCheckStarted && !force) return
        rootCheckStarted = true
        _uiState.value = _uiState.value.copy(root = RootAvailability.CHECKING)
        viewModelScope.launch {
            val available = withContext(Dispatchers.IO) { RootShell.isRootAvailable() }
            _uiState.value = _uiState.value.copy(
                root = if (available) RootAvailability.AVAILABLE else RootAvailability.UNAVAILABLE
            )
            if (available) {
                // The HyperOS property may only be readable this way now.
                refresh()
            }
        }
    }

    // ------------------------------------------------------------- keyboard

    /**
     * Runs the root flip off the main thread. [onFallback] runs on the main
     * thread when the flip could not happen, so the caller can open the
     * chooser, the same fallback the Quick Settings tile uses.
     */
    fun flip(onFallback: () -> Unit) {
        if (_uiState.value.flipInProgress || !_uiState.value.rootAvailable) return
        _uiState.value = _uiState.value.copy(flipInProgress = true)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { flipper.flip() }
            _uiState.value = _uiState.value.copy(flipInProgress = false)
            when (result) {
                KeyboardFlip.Result.SWITCHED -> {
                    refresh()
                    _messages.emit(getApplication<Application>().getString(R.string.keyboard_switched))
                }
                KeyboardFlip.Result.UNAVAILABLE -> {
                    _messages.emit(getApplication<Application>().getString(R.string.keyboard_set_first))
                    onFallback()
                }
                KeyboardFlip.Result.FAILED -> {
                    _messages.emit(getApplication<Application>().getString(R.string.tile_fallback_toast))
                    onFallback()
                }
            }
        }
    }

    // ------------------------------------------------------------ private DNS

    fun setPrivateDns(enabled: Boolean) {
        val state = _uiState.value
        if (state.privateDnsBusy || !state.rootAvailable || state.privateDnsOn == enabled) return
        _uiState.value = state.copy(privateDnsBusy = true)
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                val changed = privateDns.setEnabled(enabled)
                changed to privateDns.readState()
            }
            val (changed, fresh) = outcome
            _uiState.value = _uiState.value.copy(
                privateDnsBusy = false,
                privateDnsMode = fresh.mode,
                privateDnsSpecifier = fresh.specifier
            )
            val app = getApplication<Application>()
            _messages.emit(
                if (changed) {
                    app.getString(
                        if (enabled) R.string.private_dns_applied_on else R.string.private_dns_applied_off
                    )
                } else {
                    app.getString(R.string.misc_failed, app.getString(R.string.private_dns_title))
                }
            )
        }
    }

    // -------------------------------------------------------------- debugging

    fun setUsbDebugging(enabled: Boolean) =
        setGlobalDebugging(DebuggingConfig.KEY_USB_DEBUGGING, enabled, R.string.usb_debugging)

    fun setWirelessDebugging(enabled: Boolean) {
        if (!_uiState.value.wirelessDebuggingSupported) return
        setGlobalDebugging(
            DebuggingConfig.KEY_WIRELESS_DEBUGGING, enabled, R.string.wireless_debugging
        )
    }

    fun setUsbDebuggingSecurity(enabled: Boolean) {
        val state = _uiState.value
        if (state.debuggingBusyKey != null || !state.rootAvailable ||
            state.usbDebuggingSecurity == enabled
        ) return
        _uiState.value = state.copy(debuggingBusyKey = DebuggingConfig.KEY_USB_DEBUGGING_SECURITY_SETTING)
        viewModelScope.launch {
            val changed = withContext(Dispatchers.IO) { applyUsbDebuggingSecurity(enabled) }
            val fresh = withContext(Dispatchers.IO) { readUsbDebuggingSecurity(rootAvailable = true) }
            _uiState.value = _uiState.value.copy(
                debuggingBusyKey = null,
                usbDebuggingSecurity = fresh
            )
            emitDebuggingResult(changed, enabled, R.string.usb_debugging_security)
        }
    }

    private fun setGlobalDebugging(key: String, enabled: Boolean, @StringRes titleRes: Int) {
        val state = _uiState.value
        if (state.debuggingBusyKey != null || !state.rootAvailable) return
        _uiState.value = state.copy(debuggingBusyKey = key)
        viewModelScope.launch {
            val changed = withContext(Dispatchers.IO) {
                RootShell.run(DebuggingConfig.putCommand(key, enabled))?.success == true &&
                    readGlobalEnabled(key) == enabled
            }
            val fresh = withContext(Dispatchers.IO) { readGlobalEnabled(key) }
            val current = _uiState.value
            _uiState.value = current.copy(
                debuggingBusyKey = null,
                usbDebugging = if (key == DebuggingConfig.KEY_USB_DEBUGGING) {
                    fresh
                } else {
                    current.usbDebugging
                },
                wirelessDebugging = if (key == DebuggingConfig.KEY_WIRELESS_DEBUGGING) {
                    fresh
                } else {
                    current.wirelessDebugging
                }
            )
            emitDebuggingResult(changed, enabled, titleRes)
        }
    }

    private suspend fun emitDebuggingResult(changed: Boolean, enabled: Boolean, @StringRes titleRes: Int) {
        val app = getApplication<Application>()
        _messages.emit(
            if (changed) {
                app.getString(
                    if (enabled) R.string.misc_turned_on else R.string.misc_turned_off,
                    app.getString(titleRes)
                )
            } else {
                app.getString(R.string.misc_failed, app.getString(titleRes))
            }
        )
    }

    // ------------------------------------------------------------- snapshot IO

    private fun readSnapshot(rootAvailable: Boolean): MiscUiState {
        val app = getApplication<Application>()
        val imm = app.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val enabled = imm?.enabledInputMethodList.orEmpty()
        val enabledIds = enabled.map { it.id }.toSet()
        val currentId = flipper.currentId()
        val knownLabel = enabled.firstOrNull { it.id == currentId }
            ?.loadLabel(app.packageManager)
            ?.toString()
        val dns = privateDns.readState()
        return MiscUiState(
            root = if (rootAvailable) RootAvailability.AVAILABLE else _uiState.value.root,
            currentKeyboardId = currentId,
            currentKeyboardLabel = knownLabel
                ?: ImeIds.labelFor(currentId) ?: currentId?.substringBefore('/'),
            swiftKeyEnabled = ImeIds.SWIFTKEY_ID in enabledIds,
            gboardEnabled = ImeIds.GBOARD_ID in enabledIds,
            privateDnsMode = dns.mode,
            privateDnsSpecifier = dns.specifier,
            usbDebugging = readGlobalEnabled(DebuggingConfig.KEY_USB_DEBUGGING),
            wirelessDebugging = readGlobalEnabled(DebuggingConfig.KEY_WIRELESS_DEBUGGING),
            usbDebuggingSecurity = readUsbDebuggingSecurity(rootAvailable = rootAvailable),
            wirelessDebuggingSupported =
                Build.VERSION.SDK_INT >= DebuggingConfig.WIRELESS_DEBUGGING_MIN_API,
            hyperOs = DebuggingConfig.isHyperOs(
                Build.MANUFACTURER, Build.BRAND, Build.FINGERPRINT
            )
        )
    }

    private fun readGlobalEnabled(key: String): Boolean {
        val resolver = getApplication<Application>().contentResolver
        val value = runCatching { Settings.Global.getInt(resolver, key, 0) }.getOrDefault(0)
        return DebuggingConfig.parseEnabled(value)
    }

    /**
     * The HyperOS security switch as displayed: the persist property when
     * it can be read, the mirrored global setting otherwise.
     */
    private fun readUsbDebuggingSecurity(rootAvailable: Boolean): Boolean =
        readUsbDebuggingSecurityProperty(rootAvailable)
            ?: readGlobalEnabled(DebuggingConfig.KEY_USB_DEBUGGING_SECURITY_SETTING)

    /**
     * The property itself: true/false when getprop ran (an unset property
     * reads as empty, i.e. off), null when it could not run at all.
     */
    private fun readUsbDebuggingSecurityProperty(rootAvailable: Boolean): Boolean? {
        val plain = RootShell.readProperty(DebuggingConfig.PROP_USB_DEBUGGING_SECURITY)
        if (plain != null) return DebuggingConfig.parseEnabled(plain)
        if (!rootAvailable) return null
        val viaSu = RootShell.run("getprop ${DebuggingConfig.PROP_USB_DEBUGGING_SECURITY}", 3)
            ?.output?.trim() ?: return null
        return DebuggingConfig.parseEnabled(viaSu)
    }

    /**
     * Applies the HyperOS security switch and verifies by reading the
     * property back: `setprop` first, `resetprop` when the property
     * service refused the first write, with the mirrored global setting
     * written alongside either way (see [DebuggingConfig]).
     */
    private fun applyUsbDebuggingSecurity(enabled: Boolean): Boolean {
        RootShell.run(DebuggingConfig.securitySettingCommand(enabled))
        for (command in DebuggingConfig.securityPropertyCommands(enabled)) {
            if (RootShell.run(command)?.success != true) continue
            val verified = readUsbDebuggingSecurityProperty(rootAvailable = true)
            if (verified == enabled) return true
            if (verified == null) {
                // The property cannot be read back this way; the mirrored
                // global setting is the only evidence available.
                return readGlobalEnabled(DebuggingConfig.KEY_USB_DEBUGGING_SECURITY_SETTING) == enabled
            }
        }
        return readUsbDebuggingSecurity(rootAvailable = true) == enabled
    }
}
