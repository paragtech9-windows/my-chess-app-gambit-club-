package com.example.ui.lobby

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChessGame
import com.example.data.ChessRepository
import com.example.data.PlayerProfile
import com.example.data.SidePreference
import com.example.data.TimeControlPreset
import com.example.data.UiState
import com.example.data.unwrapFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LobbyViewModel(
    private val repository: ChessRepository,
    val currentUserId: String
) : ViewModel() {

    val profileState: StateFlow<UiState<PlayerProfile?>> = repository.observeProfile(currentUserId)
        .map<PlayerProfile?, UiState<PlayerProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing profile", firestoreError ?: error)
            emit(UiState.Error(error.unwrapFirestoreMessage("Could not load profile.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val publicTablesState: StateFlow<UiState<List<ChessGame>>> = repository.observePublicWaitingGames()
        .map<List<ChessGame>, UiState<List<ChessGame>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing open tables", firestoreError ?: error)
            emit(UiState.Error(error.unwrapFirestoreMessage("Could not load open tables.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val myGamesState: StateFlow<UiState<List<ChessGame>>> = repository.observeMyGames(currentUserId)
        .map<List<ChessGame>, UiState<List<ChessGame>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing my games", firestoreError ?: error)
            emit(UiState.Error(error.unwrapFirestoreMessage("Could not load your matches.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureProfile()
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun createGame(
        preset: TimeControlPreset,
        side: SidePreference,
        isPublic: Boolean,
        onCreated: (String) -> Unit
    ) {
        if (_isBusy.value) return
        val displayName = (profileState.value as? UiState.Success)?.data?.displayName
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.createGame(
                timeControlSeconds = preset.seconds,
                incrementSeconds = preset.incrementSeconds,
                sidePreference = side,
                isPublic = isPublic,
                creatorDisplayName = displayName
            )
            _isBusy.value = false
            result.onSuccess { code ->
                onCreated(code)
            }.onFailure { err ->
                _feedbackMessage.value = err.unwrapFirestoreMessage("Could not create room.")
            }
        }
    }

    fun joinGame(roomCode: String, onJoined: (String) -> Unit) {
        if (_isBusy.value) return
        val displayName = (profileState.value as? UiState.Success)?.data?.displayName
        _isBusy.value = true
        viewModelScope.launch {
            val result = repository.joinGameByCode(roomCode, displayName)
            _isBusy.value = false
            result.onSuccess { code ->
                onJoined(code)
            }.onFailure { err ->
                _feedbackMessage.value = err.unwrapFirestoreMessage("Could not join table.")
            }
        }
    }

    fun cancelWaitingGame(roomCode: String) {
        viewModelScope.launch {
            repository.cancelWaitingGame(roomCode)
                .onSuccess { _feedbackMessage.value = "Table $roomCode closed." }
                .onFailure { err -> _feedbackMessage.value = err.unwrapFirestoreMessage("Could not close table.") }
        }
    }

    fun updateDisplayName(newName: String, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateDisplayName(newName)
                .onSuccess {
                    _feedbackMessage.value = "Display name updated."
                    onSaved()
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.unwrapFirestoreMessage("Could not update name.")
                }
        }
    }

    private companion object {
        const val TAG = "LobbyVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
