package com.example.mediavaultapp.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediavaultapp.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val isSignUpMode: Boolean = false,
    val displayName: String = "",
    val email: String = "",
    val password: String = "",
    val nameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val isLoading: Boolean = false,
    val authError: String? = null
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun onToggleMode() {
        _uiState.update {
            it.copy(
                isSignUpMode = !it.isSignUpMode,
                nameError = null,
                emailError = null,
                passwordError = null,
                authError = null
            )
        }
    }

    fun onDisplayNameChange(value: String) {
        _uiState.update { it.copy(displayName = value, nameError = null, authError = null) }
    }

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, emailError = null, authError = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, passwordError = null, authError = null) }
    }

    fun onSubmit() {
        val state = _uiState.value
        val nameErr = if (state.isSignUpMode && state.displayName.trim().length < 2) {
            "Enter at least 2 characters"
        } else null
        val emailTrimmed = state.email.trim()
        val emailErr = if (!emailTrimmed.contains("@") || !emailTrimmed.substringAfter("@").contains(".")) {
            "Enter a valid email address"
        } else null
        val passErr = if (state.password.length < 6) {
            "Password must be at least 6 characters"
        } else null

        if (nameErr != null || emailErr != null || passErr != null) {
            _uiState.update {
                it.copy(nameError = nameErr, emailError = emailErr, passwordError = passErr)
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, authError = null) }
            val result = if (state.isSignUpMode) {
                authRepository.signUp(state.displayName, emailTrimmed, state.password)
            } else {
                authRepository.signIn(emailTrimmed, state.password)
            }
            result.onSuccess {
                _uiState.update { it.copy(isLoading = false, authError = null) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        authError = friendlyAuthError(err.message)
                    )
                }
            }
        }
    }

    private fun friendlyAuthError(raw: String?): String {
        val msg = raw.orEmpty()
        return when {
            msg.contains("credential is incorrect", ignoreCase = true) ||
                msg.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) ||
                msg.contains("wrong password", ignoreCase = true) ->
                "Incorrect email or password. Please check your details and try again."
            msg.contains("already in use", ignoreCase = true) ->
                "An account with this email already exists. Try signing in instead."
            msg.contains("network", ignoreCase = true) ->
                "No internet connection. Please check your network and try again."
            msg.contains("badly formatted", ignoreCase = true) ->
                "Please enter a valid email address."
            else -> msg.ifBlank { "Authentication failed. Please try again." }
        }
    }
}
