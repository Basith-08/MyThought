package com.asfine.mythought.viewmodel

import android.content.Context
import androidx.compose.runtime.*
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asfine.mythought.auth.AuthState
import com.asfine.mythought.auth.SessionViewModelOwner
import com.asfine.mythought.data.model.UserProfile
import com.asfine.mythought.data.repository.AuthDataSource
import com.asfine.mythought.data.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class AuthViewModel(
    private val repository: AuthDataSource = AuthRepository()
) : ViewModel() {
    val userId: String? get() = repository.currentUserId()
    var sessionOwner by mutableStateOf(SessionViewModelOwner())
        private set
    var authState by mutableStateOf<AuthState>(AuthState.Loading)
        private set
    var isSigningIn by mutableStateOf(false)
        private set
    var isLoggingOut by mutableStateOf(false)
        private set
    var authError by mutableStateOf<String?>(null)
        private set
    var profile by mutableStateOf<UserProfile?>(null)
        private set

    init { checkSession() }

    private fun resetSession() {
        sessionOwner.clear()
        sessionOwner = SessionViewModelOwner()
    }

    override fun onCleared() { sessionOwner.clear() }

    fun checkSession() {
        viewModelScope.launch {
            try {
                if (repository.isLoggedIn()) {
                    profile = repository.getCurrentUserProfile()
                    authState = AuthState.LoggedIn
                } else {
                    profile = null
                    authState = AuthState.LoggedOut
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                profile = null
                authState = AuthState.LoggedOut
                authError = "Sesi gagal dimuat. Silakan login lagi."
            }
        }
    }

    fun signIn(idToken: String) {
        if (isSigningIn || isLoggingOut) return
        isSigningIn = true
        viewModelScope.launch {
            try {
                authError = null
                repository.signInWithGoogle(idToken)
                resetSession()
                profile = repository.getCurrentUserProfile()
                authState = AuthState.LoggedIn
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                resetSession()
                profile = null
                authState = AuthState.LoggedOut
                authError = "Login Google gagal. Coba lagi."
            } finally {
                isSigningIn = false
            }
        }
    }

    fun logout(context: Context) = logout {
        CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
    }

    fun logout(clearCredentials: suspend () -> Unit) {
        if (isLoggingOut || isSigningIn) return
        isLoggingOut = true
        viewModelScope.launch {
            try {
                authError = null
                repository.logout()
                resetSession()
                profile = null
                authState = AuthState.LoggedOut
                try {
                    clearCredentials()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The backend session is already cleared. Provider cleanup is best effort.
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                authError = "Logout belum berhasil. Periksa koneksi lalu coba lagi."
            } finally {
                isLoggingOut = false
            }
        }
    }
}
