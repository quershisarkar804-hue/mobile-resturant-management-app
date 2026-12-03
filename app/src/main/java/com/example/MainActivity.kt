package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.core.stringsFor
import com.example.data.AiSupportRepository
import com.example.data.OperationsRepository
import com.example.data.RestaurantRepository
import com.example.data.UiState
import com.example.data.WorkspaceMode
import com.example.ui.components.RestaurantFlowHeader
import com.example.ui.screens.AdminWorkspaceScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CustomerWorkspaceScreen
import com.example.ui.screens.OwnerWorkspaceScreen
import com.example.ui.screens.PosWorkspaceScreen
import com.example.ui.state.AiAssistantViewModel
import com.example.ui.state.MainViewModel
import com.example.ui.theme.RestaurantFlowTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent before Compose UI or any Firebase operation.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            RestaurantFlowRoot()
        }
    }
}

@Composable
fun RestaurantFlowRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        RestaurantFlowTheme(darkTheme = false) {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        val uid = user.uid
        val userEmail = user.email.orEmpty()
        val userName = user.displayName?.takeIf { it.isNotBlank() } ?: "RestaurantFlow Member"
        key(uid) {
            AuthenticatedAppShell(
                currentUserId = uid,
                currentUserEmail = userEmail,
                currentUserName = userName,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    currentUserEmail: String,
    currentUserName: String,
    onSignedOut: () -> Unit
) {
    val mainViewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(
                    restaurantRepo = RestaurantRepository(db),
                    opsRepo = OperationsRepository(db),
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    currentUserName = currentUserName
                )
            }
        }
    )

    val aiViewModel: AiAssistantViewModel = viewModel(
        key = "ai_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AiAssistantViewModel(
                    aiRepo = AiSupportRepository(db),
                    opsRepo = OperationsRepository(db),
                    currentUserId = currentUserId,
                    currentUserName = currentUserName
                )
            }
        }
    )

    val profileState by mainViewModel.userProfileState.collectAsStateWithLifecycle()
    val bannerMessage by mainViewModel.bannerMessage.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val darkTheme = profile?.darkTheme ?: false
    val langCode = profile?.preferredLanguage ?: "en"
    val activeWorkspace = WorkspaceMode.safeValueOf(profile?.activeWorkspace)
    val strings = remember(langCode) { stringsFor(langCode) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            mainViewModel.clearBanner()
        }
    }

    BackHandler(enabled = activeWorkspace != WorkspaceMode.CUSTOMER) {
        mainViewModel.setWorkspace(WorkspaceMode.CUSTOMER)
    }

    RestaurantFlowTheme(darkTheme = darkTheme) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                RestaurantFlowHeader(
                    strings = strings,
                    activeWorkspace = activeWorkspace,
                    isPlatformAdmin = mainViewModel.isPlatformAdmin,
                    darkTheme = darkTheme,
                    onSelectWorkspace = { mainViewModel.setWorkspace(it) },
                    onToggleLanguage = {
                        mainViewModel.setLanguage(if (langCode == "en") "ur" else "en")
                    },
                    onToggleDarkTheme = {
                        mainViewModel.setDarkTheme(!darkTheme)
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    when (activeWorkspace) {
                        WorkspaceMode.CUSTOMER -> CustomerWorkspaceScreen(
                            strings = strings,
                            mainViewModel = mainViewModel,
                            aiViewModel = aiViewModel,
                            darkTheme = darkTheme,
                            onSignedOut = onSignedOut
                        )
                        WorkspaceMode.OWNER -> OwnerWorkspaceScreen(
                            strings = strings,
                            mainViewModel = mainViewModel,
                            aiViewModel = aiViewModel
                        )
                        WorkspaceMode.POS -> PosWorkspaceScreen(
                            mainViewModel = mainViewModel
                        )
                        WorkspaceMode.ADMIN -> AdminWorkspaceScreen(
                            mainViewModel = mainViewModel
                        )
                    }
                }
            }
        }
    }
}
