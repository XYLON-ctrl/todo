package com.xylon.todo.feature.auth.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xylon.todo.core.auth.auth.AuthRepository
import com.xylon.todo.core.auth.auth.AuthState
import com.xylon.todo.core.auth.auth.AuthUser
import com.xylon.todo.core.auth.profile.ProfileRepository
import com.xylon.todo.core.common.AppError
import com.xylon.todo.core.common.TodoResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AccountUiState(
    val user: AuthUser? = null,
    val signingOut: Boolean = false,
    /** Authoritative name from `profiles`; null until loaded or when the row is unavailable. */
    val profileDisplayName: String? = null,
)

/**
 * Minimal account surface: who is signed in, and how to sign out. It follows the central
 * `AuthState`, so the name and email always match the live session and never a stale copy.
 */
@HiltViewModel
class AccountViewModel @Inject constructor(
    private val repository: AuthRepository,
    private val profileRepository: ProfileRepository,
) : ViewModel() {

    private val signingOut = MutableStateFlow(false)

    /**
     * Loaded once per signed-in user. A failure is deliberately not surfaced: the screen falls
     * back to the session metadata, so a missing table or an offline device never turns the
     * account screen into an error state.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val profileDisplayName: Flow<String?> = repository.authState
        .map { (it as? AuthState.Authenticated)?.user?.id }
        .distinctUntilChanged()
        .flatMapLatest { userId ->
            flowOf(userId?.let { profileRepository.profile(it).getOrNull()?.displayName })
        }

    val uiState: StateFlow<AccountUiState> = combine(
        repository.authState,
        signingOut,
        profileDisplayName,
    ) { authState, isSigningOut, displayName ->
        AccountUiState(
            user = (authState as? AuthState.Authenticated)?.user,
            signingOut = isSigningOut,
            profileDisplayName = displayName,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = AccountUiState(),
    )

    private val _events = Channel<AccountEvent>(Channel.BUFFERED)
    val events: Flow<AccountEvent> = _events.receiveAsFlow()

    fun signOut() {
        if (signingOut.value) return
        signingOut.value = true
        viewModelScope.launch {
            val result = repository.signOut()
            signingOut.value = false
            if (result is TodoResult.Failure) {
                // The local session is cleared even when the server call fails, so the user is
                // signed out regardless; the message only explains the remote part.
                _events.send(AccountEvent.SignOutFailed(result.error))
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

sealed interface AccountEvent {
    data class SignOutFailed(val error: AppError) : AccountEvent
}
