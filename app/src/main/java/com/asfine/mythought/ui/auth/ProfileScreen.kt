package com.asfine.mythought.ui.auth

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.asfine.mythought.core.Config.APP_NAME
import com.asfine.mythought.ui.components.AppTopBar
import com.asfine.mythought.ui.components.JournalCard
import com.asfine.mythought.ui.components.contentWidth

@Composable
fun ProfileScreen(
    name: String,
    email: String,
    photoUrl: String?,
    isFingerprintEnabled: Boolean,
    onFingerprintToggle: (Boolean) -> Unit,
    isDarkModeEnabled: Boolean,
    onDarkModeToggle: (Boolean) -> Unit,
    isLoggingOut: Boolean,
    authError: String?,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val isBiometricAvailable = remember(context) {
        isBiometricReady(context)
    }
    var showAboutDialog by remember { mutableStateOf(false) }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { androidx.compose.material3.Text("Tentang Aplikasi") },
            text = {
                androidx.compose.material3.Text(
                    "$APP_NAME membantu kamu menulis dan menyimpan pikiran harian secara aman."
                )
            },
            confirmButton = {
                Button(modifier = Modifier.heightIn(min = 48.dp), onClick = { showAboutDialog = false }) {
                    androidx.compose.material3.Text("Tutup")
                }
            }
        )
    }

    Scaffold(topBar = { AppTopBar("Profil", "") }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .contentWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            JournalCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (!photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = "Foto profil Google",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .widthIn(max = 64.dp)
                                .aspectRatio(1f)
                                .clip(CircleShape)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.AccountCircle,
                            contentDescription = "Foto profil default",
                            modifier = Modifier.widthIn(max = 64.dp).aspectRatio(1f)
                        )
                    }

                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        androidx.compose.material3.Text(
                            text = name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        androidx.compose.material3.Text(
                            text = email,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            ProfileSwitchItem(
                title = "Fingerprint",
                subtitle = if (isBiometricAvailable) {
                    if (isFingerprintEnabled) "Aktif" else "Nonaktif"
                } else {
                    "Tidak tersedia di perangkat"
                },
                checked = isFingerprintEnabled && isBiometricAvailable,
                enabled = isBiometricAvailable,
                onCheckedChange = onFingerprintToggle
            )

            ProfileSwitchItem(
                title = "Dark Mode",
                subtitle = if (isDarkModeEnabled) "Aktif" else "Nonaktif",
                checked = isDarkModeEnabled,
                onCheckedChange = onDarkModeToggle
            )

            JournalCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { showAboutDialog = true }
            ) {
                androidx.compose.material3.Text(
                    text = "Tentang Aplikasi",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyLarge
                )
            }

            JournalPreferences()
            Spacer(modifier = Modifier.height(8.dp))

            if (authError != null) {
                androidx.compose.material3.Text(authError, color = MaterialTheme.colorScheme.error)
            }
            Button(
                enabled = !isLoggingOut,
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                androidx.compose.material3.Text(if (isLoggingOut) "Keluar..." else "Logout")
            }
        }
    }
}

@Composable
private fun ProfileSwitchItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    JournalCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                androidx.compose.material3.Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                androidx.compose.material3.Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = title },
                checked = checked,
                enabled = enabled,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

private fun isBiometricReady(context: Context): Boolean {
    val biometricManager = BiometricManager.from(context)
    val result = biometricManager.canAuthenticate(
        BiometricManager.Authenticators.BIOMETRIC_WEAK
    )
    return result == BiometricManager.BIOMETRIC_SUCCESS
}