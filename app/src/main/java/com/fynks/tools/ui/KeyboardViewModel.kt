package com.fynks.tools.ui

import com.fynks.tools.R

import android.app.Application
import android.content.Context
import android.view.inputmethod.InputMethodManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fynks.tools.core.ImeIds
import com.fynks.tools.keyboard.KeyboardFlip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Snapshot of the device's keyboards for the Keyboard tab. The chooser
 * itself lives in PickerActivity (it needs its own opaque window); this
 * ViewModel only reads state and runs the optional root flip.
 */
data class KeyboardUiState(
    val currentId: String? = null,
    val currentLabel: String? = null,
    val swiftKeyEnabled: Boolean = false,
    val gboardEnabled: Boolean = false,
    val flipInProgress: Boolean = false
) {
    /** Label of the keyboard a flip would switch to, when known. */
    val flipTargetLabel: String? get() = ImeIds.otherLabel(currentId)
}

class KeyboardViewModel(application: Application) : AndroidViewModel(application) {

    private val flipper = KeyboardFlip(application)

    private val _uiState = MutableStateFlow(KeyboardUiState())
    val uiState: StateFlow<KeyboardUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        refresh()
    }

    /** Re-reads the enabled keyboards and the current one. Cheap; call on resume. */
    fun refresh() {
        viewModelScope.launch {
            val state = withContext(Dispatchers.IO) { readState() }
            _uiState.value = state.copy(flipInProgress = _uiState.value.flipInProgress)
        }
    }

    private fun readState(): KeyboardUiState {
        val app = getApplication<Application>()
        val imm = app.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val enabled = imm?.enabledInputMethodList.orEmpty()
        val enabledIds = enabled.map { it.id }.toSet()
        val currentId = flipper.currentId()
        val knownLabel = enabled.firstOrNull { it.id == currentId }
            ?.loadLabel(app.packageManager)
            ?.toString()
        return KeyboardUiState(
            currentId = currentId,
            currentLabel = knownLabel ?: ImeIds.labelFor(currentId) ?: currentId?.substringBefore('/'),
            swiftKeyEnabled = ImeIds.SWIFTKEY_ID in enabledIds,
            gboardEnabled = ImeIds.GBOARD_ID in enabledIds
        )
    }

    /**
     * Runs the root flip off the main thread. [onFallback] runs on the main
     * thread when the flip could not happen, so the caller can open the
     * chooser, the same fallback the Quick Settings tile uses.
     */
    fun flip(onFallback: () -> Unit) {
        if (_uiState.value.flipInProgress) return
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
}
