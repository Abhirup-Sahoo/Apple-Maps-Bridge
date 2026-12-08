package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.BridgeLinkEntity
import com.example.data.BridgeRepository
import com.example.data.PreferencesRepository
import com.example.data.ThemeMode
import com.example.data.UserPreferences
import com.example.engine.AppleMapsLinkType
import com.example.engine.AppleMapsParseResult
import com.example.engine.AppleMapsUrlParser
import com.example.engine.HandoffPreference
import com.example.engine.ResolutionStatus
import com.example.engine.ShortLinkResolver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LegalDocumentType(val title: String) {
    ABOUT("About Apple Maps Bridge"),
    PRIVACY("Privacy Policy"),
    TERMS("Terms & Compliance")
}

sealed class DestinationUiState {
    data object Idle : DestinationUiState()
    data class Resolving(val originalUrl: String) : DestinationUiState()
    data class Ready(val result: AppleMapsParseResult) : DestinationUiState()
    data class Error(val result: AppleMapsParseResult) : DestinationUiState()
}

data class BridgeUiState(
    val inputUrl: String = "",
    val inputError: String? = null,
    val destinationState: DestinationUiState = DestinationUiState.Idle,
    val recentLinks: List<BridgeLinkEntity> = emptyList(),
    val savedLinks: List<BridgeLinkEntity> = emptyList(),
    val isActiveDestinationSaved: Boolean = false,
    val preferences: UserPreferences = UserPreferences(),
    val isMapKitTokenConfigured: Boolean = false,
    val snackbarMessage: String? = null
)

class BridgeViewModel(
    private val repository: BridgeRepository,
    private val preferencesRepository: PreferencesRepository,
    private val shortLinkResolver: ShortLinkResolver = ShortLinkResolver()
) : ViewModel() {

    private val _inputUrl = MutableStateFlow("")
    private val _inputError = MutableStateFlow<String?>(null)
    private val _destinationState = MutableStateFlow<DestinationUiState>(DestinationUiState.Idle)
    private val _snackbarMessage = MutableStateFlow<String?>(null)

    private val _openDestinationTrigger = MutableStateFlow(0L)
    val openDestinationTrigger: StateFlow<Long> = _openDestinationTrigger.asStateFlow()

    val mapKitTokenForPreview: String? = BuildConfig.APPLE_MAPS_TOKEN
        .takeIf { it.isNotBlank() && it != "AWAITING_APPLE_DEVELOPER_TOKEN" }

    val uiState: StateFlow<BridgeUiState> = combine(
        _inputUrl,
        _inputError,
        _destinationState,
        repository.recentLinks,
        repository.savedLinks,
        preferencesRepository.preferences,
        _snackbarMessage
    ) { values ->
        val inputUrl = values[0] as String
        val inputError = values[1] as String?
        val destState = values[2] as DestinationUiState
        @Suppress("UNCHECKED_CAST")
        val recents = values[3] as List<BridgeLinkEntity>
        @Suppress("UNCHECKED_CAST")
        val saved = values[4] as List<BridgeLinkEntity>
        val prefs = values[5] as UserPreferences
        val snackbar = values[6] as String?

        val activeUrl = when (destState) {
            is DestinationUiState.Ready -> destState.result.originalUrl
            is DestinationUiState.Error -> destState.result.originalUrl
            else -> null
        }
        val isSaved = activeUrl != null && saved.any { it.originalUrl == activeUrl }

        BridgeUiState(
            inputUrl = inputUrl,
            inputError = inputError,
            destinationState = destState,
            recentLinks = recents,
            savedLinks = saved,
            isActiveDestinationSaved = isSaved,
            preferences = prefs,
            isMapKitTokenConfigured = mapKitTokenForPreview != null,
            snackbarMessage = snackbar
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BridgeUiState(
            isMapKitTokenConfigured = mapKitTokenForPreview != null
        )
    )

    fun onInputChanged(value: String) {
        _inputUrl.value = value
        _inputError.value = null
    }

    fun clearInput() {
        _inputUrl.value = ""
        _inputError.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun handleIncomingIntent(rawPayload: String) {
        val extracted = AppleMapsUrlParser.extractFirstAppleMapsUrl(rawPayload) ?: rawPayload.trim()
        _inputUrl.value = extracted
        inspectInput(extracted)
    }

    fun inspectInput(rawInput: String) {
        val extracted = AppleMapsUrlParser.extractFirstAppleMapsUrl(rawInput) ?: rawInput.trim()
        val parsed = AppleMapsUrlParser.parse(extracted)

        if (!parsed.isUsable) {
            _inputError.value = parsed.errorMessage ?: "Enter a valid HTTPS Apple Maps link."
            return
        }

        _inputError.value = null
        _openDestinationTrigger.update { it + 1L }

        if (parsed.type == AppleMapsLinkType.SHORT_LINK &&
            parsed.resolutionStatus == ResolutionStatus.SHORT_LINK_PENDING
        ) {
            resolveShortLink(parsed.originalUrl)
        } else {
            _destinationState.value = DestinationUiState.Ready(parsed)
            persistIfEnabled(parsed)
        }
    }

    fun retryShortLinkResolution() {
        val current = (_destinationState.value as? DestinationUiState.Ready)?.result ?: return
        resolveShortLink(current.originalUrl)
    }

    private fun resolveShortLink(originalUrl: String) {
        _destinationState.value = DestinationUiState.Resolving(originalUrl)
        viewModelScope.launch {
            val resolved = shortLinkResolver.resolve(originalUrl)
            _destinationState.value = DestinationUiState.Ready(resolved)
            persistIfEnabled(resolved)
        }
    }

    private fun persistIfEnabled(result: AppleMapsParseResult) {
        viewModelScope.launch {
            if (uiState.value.preferences.saveRecentHistory) {
                repository.recordInspection(result)
            }
        }
    }

    fun openStoredEntry(entity: BridgeLinkEntity) {
        val result = entity.toParseResult()
        _inputError.value = null
        _destinationState.value = DestinationUiState.Ready(result)
        _openDestinationTrigger.update { it + 1L }
    }

    fun toggleSaveActiveDestination() {
        val ready = _destinationState.value as? DestinationUiState.Ready ?: return
        val currentlySaved = uiState.value.isActiveDestinationSaved
        viewModelScope.launch {
            repository.setSaved(ready.result, !currentlySaved)
            _snackbarMessage.value = if (!currentlySaved) {
                "Saved to local bookmarks"
            } else {
                "Removed from saved bookmarks"
            }
        }
    }

    fun deleteHistoryEntry(entity: BridgeLinkEntity) {
        viewModelScope.launch {
            repository.deleteEntry(entity)
        }
    }

    fun removeSaved(entity: BridgeLinkEntity) {
        viewModelScope.launch {
            repository.removeSaved(entity)
        }
    }

    fun clearUnsavedRecents() {
        viewModelScope.launch {
            repository.clearUnsavedRecents()
            _snackbarMessage.value = "Cleared unsaved recent links"
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun setHandoffPreference(preference: HandoffPreference) {
        viewModelScope.launch {
            preferencesRepository.setHandoffPreference(preference)
        }
    }

    fun setSaveRecentHistory(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSaveRecentHistory(enabled)
        }
    }

    class Factory(
        private val repository: BridgeRepository,
        private val preferencesRepository: PreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BridgeViewModel(
                repository = repository,
                preferencesRepository = preferencesRepository
            ) as T
        }
    }
}
