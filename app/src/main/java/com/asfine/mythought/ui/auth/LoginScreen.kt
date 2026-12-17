package com.asfine.mythought.ui.auth

import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.asfine.mythought.core.Config.APP_NAME
import com.asfine.mythought.core.GoogleConfig
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    isSigningIn: Boolean,
    authError: String?,
    onGoogleLogin: (String) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var loginError by remember { mutableStateOf<String?>(null) }
    var isAttempting by remember { mutableStateOf(false) }

    Scaffold { padding ->
        com.asfine.mythought.ui.components.CenteredContent(
            modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        ) {
            Text(
                text = "🧠",
                style = MaterialTheme.typography.displayLarge
            )
            Spacer(
                Modifier.height(16.dp)
            )
            Text(
                text = APP_NAME,
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(
                Modifier.height(8.dp)
            )
            Text(
                "Masuk untuk mulai menulis."
            )
            val activeError = loginError ?: authError
            if (!activeError.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = activeError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(
                Modifier.height(32.dp)
            )
            suspend fun requestGoogleCredential(): GetCredentialResponse {
                val googleOption = GetSignInWithGoogleOption.Builder(
                    GoogleConfig.WEB_CLIENT_ID
                ).build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleOption)
                    .build()
                return credentialManager.getCredential(context = context, request = request)
            }

            val attemptGoogleSignIn: () -> Unit = {
                coroutineScope.launch {
                    loginError = null
                    isAttempting = true
                    try {
                        val result = requestGoogleCredential()
                        val credential = result.credential

                        if (
                            credential is CustomCredential &&
                            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                        ) {
                            val googleCredential = GoogleIdTokenCredential
                                .createFrom(credential.data)
                            onGoogleLogin(googleCredential.idToken)
                        } else {
                            loginError = "Tipe kredensial tidak didukung."
                        }
                    } catch (e: NoCredentialException) {
                        Log.e("GoogleSignIn", "Tidak ada kredensial Google tersedia", e)
                        loginError = "Login Google belum tersedia. Periksa akun dan konfigurasi Google."
                    } catch (_: GoogleIdTokenParsingException) {
                        loginError = "Gagal membaca token Google."
                    } catch (e: GetCredentialException) {
                        Log.e("GoogleSignIn", "Gagal meminta kredensial: ${e.type}", e)
                        loginError = "Login Google dibatalkan atau gagal."
                    } catch (e: Exception) {
                        loginError = e.message ?: "Terjadi kesalahan saat login Google."
                    } finally {
                        isAttempting = false
                    }
                }
            }

            val isBusy = isSigningIn || isAttempting

            Button(
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                onClick = attemptGoogleSignIn
            ) {
                if (isBusy) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                } else {
                    Text(if (activeError.isNullOrBlank()) "Masuk dengan Google" else "Coba Lagi")
                }
            }
        }
    }
}