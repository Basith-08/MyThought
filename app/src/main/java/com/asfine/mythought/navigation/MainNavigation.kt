package com.asfine.mythought.navigation

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.asfine.mythought.data.JournalGraph
import com.asfine.mythought.data.local.EditorSessions
import com.asfine.mythought.ui.write.JournalEditorRoute
import com.asfine.mythought.ui.dashboard.ReflectionScreen
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.ui.res.stringResource
import com.asfine.mythought.R
import kotlinx.coroutines.launch
import com.asfine.mythought.data.DraftStore
import com.asfine.mythought.viewmodel.DraftViewModel
import androidx.navigation.compose.*
import com.asfine.mythought.ui.components.BottomBar
import com.asfine.mythought.ui.components.RequestStatus
import com.asfine.mythought.ui.components.ProtectedContent
import com.asfine.mythought.ui.history.HistoryScreen
import com.asfine.mythought.ui.write.WriteThoughtScreen
import com.asfine.mythought.viewmodel.ThoughtViewModel
import com.asfine.mythought.ui.dashboard.DashboardScreen
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.asfine.mythought.ui.auth.ProfileScreen
import com.asfine.mythought.ui.detail.ThoughtDetailScreen
import com.asfine.mythought.viewmodel.AuthViewModel
import com.asfine.mythought.viewmodel.DashboardViewModel
import com.asfine.mythought.viewmodel.DetailViewModel


@Composable
fun MainNavigation(
    authVm: AuthViewModel,
    isDarkModeEnabled: Boolean,
    onDarkModeToggle: (Boolean) -> Unit,
    isFingerprintEnabled: Boolean,
    onFingerprintToggle: (Boolean) -> Unit,
    openEditorRequest: Int = 0
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val lifecycleOwner = LocalLifecycleOwner.current
    // Authentication is deliberately not restored from saved instance state.
    var isUnlocked by remember(isFingerprintEnabled) {
        mutableStateOf(!isFingerprintEnabled)
    }
    var shouldLockOnNextStart by remember(isFingerprintEnabled) { mutableStateOf(false) }
    var shouldAutoPrompt by remember(isFingerprintEnabled) { mutableStateOf(isFingerprintEnabled) }
    var biometricError by remember { mutableStateOf<String?>(null) }

    val requestBiometricUnlock = {
        shouldAutoPrompt = false
        if (activity == null || !isBiometricReady(context)) {
            biometricError = "Biometrik belum tersedia. Periksa pengaturan biometrik perangkat, lalu coba lagi."
        } else {
            promptBiometric(
                activity = activity,
                onSuccess = {
                    biometricError = null
                    shouldLockOnNextStart = false
                    isUnlocked = true
                },
                onError = { message ->
                    biometricError = message
                }
            )
        }
    }

    val navController = rememberNavController()
    val backStackEntry = navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry.value?.destination?.route
    val owner = requireNotNull(authVm.userId)
    val navigationScope = rememberCoroutineScope()
    var navigating by remember { mutableStateOf(false) }
    LaunchedEffect(owner) { JournalGraph.start(owner) }
    LaunchedEffect(openEditorRequest) {
        if(openEditorRequest > 0) navController.navigateSingleTop(Screen.Write.route)
    }
    val vm: ThoughtViewModel = viewModel()
    val dashboardVm: DashboardViewModel = viewModel()

    DisposableEffect(lifecycleOwner, isFingerprintEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (!isFingerprintEnabled) {
                return@LifecycleEventObserver
            }
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    shouldLockOnNextStart = true
                    isUnlocked = false
                    shouldAutoPrompt = false
                }
                Lifecycle.Event.ON_START -> {
                    if (shouldLockOnNextStart) {
                        biometricError = null
                        shouldAutoPrompt = true
                        isUnlocked = false
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(isUnlocked, shouldAutoPrompt, activity) {
        if (!isUnlocked && shouldAutoPrompt) {
            requestBiometricUnlock()
        }
    }

    ProtectedContent(
        isUnlocked = isUnlocked,
        lockedContent = {
            BiometricLockScreen(error = biometricError, onUnlock = requestBiometricUnlock)
        }
    ) {
    Scaffold(
        topBar = { com.asfine.mythought.ui.components.InitialCacheStatus(owner) },
        bottomBar = {
            BottomBar(
                currentRoute = currentRoute,
                onNavigate = { route ->
                    if(!navigating) navigationScope.launch {
                        navigating=true
                        val slot = when(currentRoute) {
                            Screen.Write.route -> "new"
                            "editor/{id}" -> backStackEntry.value?.arguments?.getString("id")
                            else -> null
                        }
                        if(slot == null || EditorSessions.get(owner,slot).flush()) navController.navigateSingleTop(route)
                        navigating=false
                    }
                }
            )
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Dashboard.route,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        ) {
            composable(
                route = Screen.Detail.route,
                arguments = listOf(
                    navArgument("id") {
                        type = NavType.StringType
                    }
                )
            ) { backStack ->
                val id = backStack.arguments
                    ?.getString("id")
                    ?: return@composable
                val vm: DetailViewModel = viewModel()
                LaunchedEffect(id) {
                    JournalGraph.store.changes.collect { vm.load(id) }
                }
                val thought = vm.thought
                if (thought == null) {
                    RequestStatus(vm.isLoading, vm.errorMessage) { vm.load(id) }
                } else {
                    ThoughtDetailScreen(
                        thought = thought,
                        isSaving = vm.isSaving,
                        isDeleting = vm.isDeleting,
                        errorMessage = vm.errorMessage,
                        onUpdate = { newContent, tags, mood, onSaved ->
                            vm.updateThought(
                                id = id,
                                content = newContent,
                                tags = tags,
                                mood = mood
                            ) {
                                onSaved()
                            }
                        },
                        onEditRequest = { navController.navigate("editor/$id") },
                        onDelete = {
                            vm.deleteThought(id) {
                                navController.popBackStack()
                            }
                        }
                    )
                }
            }
            composable(Screen.Dashboard.route) {
                val summary = dashboardVm.summary
                if (summary == null) {
                    RequestStatus(dashboardVm.isRefreshing, dashboardVm.errorMessage, dashboardVm::loadDashboard)
                } else {
                    DashboardScreen(
                        summary = summary,
                        errorMessage = dashboardVm.errorMessage,
                        isRefreshing = dashboardVm.isRefreshing,
                        onRefresh = {
                            dashboardVm.loadDashboard()
                            JournalGraph.schedule(owner)
                        },
                        onWrite = {
                            navController.navigateSingleTop(Screen.Write.route)
                        },
                        onReflection = { navController.navigate("reflection") },
                        onHistory = {
                            navController.navigateSingleTop(Screen.History.route)
                        },
                        onThoughtClick = { thought ->
                            navController.navigate(
                                Screen.Detail.createRoute(thought.id)
                            )
                        }
                    )
                }
            }
            composable(Screen.Write.route) {
                JournalEditorRoute(owner,"new") {
                    navController.navigate(Screen.History.route) {
                        popUpTo(Screen.Write.route) { inclusive=true }
                        launchSingleTop=true
                    }
                }
            }
            composable("editor/{id}",arguments=listOf(navArgument("id") { type=NavType.StringType })) { entry ->
                val id = requireNotNull(entry.arguments?.getString("id"))
                JournalEditorRoute(owner,id) { navController.popBackStack() }
            }
            composable("reflection") {
                ReflectionScreen(owner) { id -> navController.navigate(Screen.Detail.createRoute(id)) }
            }
            composable(Screen.History.route) {
                HistoryScreen(
                    thoughts = vm.thoughts,
                    searchQuery = vm.searchQuery,
                    selectedTag = vm.selectedTag,
                    availableTags = vm.availableTags,
                    isLoadingTags = vm.isLoadingTags,
                    tagsError = vm.tagsError,
                    onSearchChange = vm::updateSearchQuery,
                    onTagSelected = vm::selectTag,
                    onResetFilters = vm::resetFilters,
                    onRetryTags = vm::loadTags,
                    isRefreshing = vm.isRefreshing,
                    isLoadingMore = vm.isLoadingMore,
                    hasMore = vm.hasMore,
                    errorMessage = vm.errorMessage,
                    onLoadMore = vm::loadMore,
                    onRefresh = {
                        vm.loadThoughts()
                        vm.loadTags()
                        JournalGraph.schedule(owner)
                    },
                    onThoughtClick = { thought ->
                        navController.navigate(
                            Screen.Detail.createRoute(
                                thought.id
                            )
                        )
                    }
                )
            }

            composable(Screen.Profile.route) {
                val profile = authVm.profile
                ProfileScreen(
                    name = profile?.name ?: "Pengguna",
                    email = profile?.email ?: "-",
                    photoUrl = profile?.photoUrl,
                    isFingerprintEnabled = isFingerprintEnabled,
                    onFingerprintToggle = onFingerprintToggle,
                    isDarkModeEnabled = isDarkModeEnabled,
                    onDarkModeToggle = onDarkModeToggle,
                    isLoggingOut = authVm.isLoggingOut,
                    authError = authVm.authError,
                    onLogout = { authVm.logout(context) }
                )
            }
        }
    }
    }
}

@Composable
private fun BiometricLockScreen(
    error: String?,
    onUnlock: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Aplikasi terkunci",
            style = MaterialTheme.typography.headlineSmall
        )
        androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Verifikasi fingerprint untuk melanjutkan.",
            style = MaterialTheme.typography.bodyMedium
        )
        if (!error.isNullOrBlank()) {
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onUnlock,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Buka dengan Fingerprint")
        }
    }
}

private fun isBiometricReady(context: Context): Boolean {
    val manager = BiometricManager.from(context)
    return manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
        BiometricManager.BIOMETRIC_SUCCESS
}

private fun promptBiometric(
    activity: FragmentActivity,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val promptInfo = BiometricPrompt.PromptInfo.Builder()
        .setTitle("Verifikasi Fingerprint")
        .setSubtitle("Konfirmasi identitas untuk masuk")
        .setNegativeButtonText("Batal")
        .build()

    val biometricPrompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onError(errString.toString())
            }

            override fun onAuthenticationFailed() {
                onError("Fingerprint tidak cocok. Coba lagi.")
            }
        }
    )
    biometricPrompt.authenticate(promptInfo)
}