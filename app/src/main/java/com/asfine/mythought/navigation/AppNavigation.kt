package com.asfine.mythought.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.asfine.mythought.auth.AuthState
import com.asfine.mythought.ui.auth.LoginScreen
import com.asfine.mythought.ui.auth.SplashScreen
import com.asfine.mythought.viewmodel.AuthViewModel

@Composable
fun AppNavigation(
    isDarkModeEnabled: Boolean,
    onDarkModeToggle: (Boolean) -> Unit,
    isFingerprintEnabled: Boolean,
    onFingerprintToggle: (Boolean) -> Unit,
    openEditorRequest: Int = 0
) {
    val authVm: AuthViewModel = viewModel()
    when (authVm.authState) {
        AuthState.Loading -> {
            SplashScreen()
        }
        AuthState.LoggedOut -> {
            LoginScreen(
                isSigningIn = authVm.isSigningIn || authVm.isLoggingOut,
                authError = authVm.authError,
                onGoogleLogin = { idToken ->
                    authVm.signIn(idToken)
                }
            )
        }
        AuthState.LoggedIn -> {
            key(authVm.sessionOwner) {
                CompositionLocalProvider(LocalViewModelStoreOwner provides authVm.sessionOwner) {
                    MainNavigation(
                        authVm = authVm,
                        openEditorRequest = openEditorRequest,
                        isDarkModeEnabled = isDarkModeEnabled,
                        onDarkModeToggle = onDarkModeToggle,
                        isFingerprintEnabled = isFingerprintEnabled,
                        onFingerprintToggle = onFingerprintToggle
                    )
                }
            }
        }
    }
}