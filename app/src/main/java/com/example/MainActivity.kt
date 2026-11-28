package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.CoupleRepository
import com.example.data.model.ThemeMode
import com.example.data.prefs.UserPreferencesManager
import com.example.notifications.DuoNotificationHelper
import com.example.security.E2eeCryptoManager
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MainScreen
import com.example.ui.theme.DuoNidoTheme
import com.example.ui.viewmodel.DuoViewModel
import com.example.utils.signOutUser
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialTab = intent?.getIntExtra("target_tab", 0) ?: 0
        setContent {
            DuoNidoAppRoot(initialTab = initialTab)
        }
    }
}

@Composable
fun DuoNidoAppRoot(
    initialTab: Int = 0,
    auth: FirebaseAuth = Firebase.auth
) {
    val context = LocalContext.current
    val prefsManager = remember(context) { UserPreferencesManager(context.applicationContext) }
    val themeMode by prefsManager.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    DuoNidoTheme(themeMode = themeMode) {
        val user = currentUser
        if (user == null) {
            AuthScreen(onAuthSuccess = { })
        } else {
            val uid = user.uid
            val defaultName = user.displayName?.takeIf { it.isNotBlank() } ?: "Mi Amor"
            key(uid) {
                AuthenticatedDuoContent(
                    currentUserId = uid,
                    defaultDisplayName = defaultName,
                    initialTab = initialTab
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedDuoContent(
    currentUserId: String,
    defaultDisplayName: String,
    initialTab: Int
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val duoViewModel: DuoViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val repo = CoupleRepository(db)
                val prefs = UserPreferencesManager(app)
                val crypto = E2eeCryptoManager(app)
                val notif = DuoNotificationHelper(app)
                DuoViewModel(
                    repository = repo,
                    prefsManager = prefs,
                    cryptoManager = crypto,
                    notificationHelper = notif,
                    appContext = app,
                    currentUserId = currentUserId,
                    defaultDisplayName = defaultDisplayName
                )
            }
        }
    )

    MainScreen(
        viewModel = duoViewModel,
        initialTab = initialTab,
        onSignOut = {
            signOutUser(credentialManager = credentialManager, scope = scope)
        }
    )
}
