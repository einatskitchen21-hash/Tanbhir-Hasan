package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.ui.MainApp
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.AudioVerseTheme
import com.example.viewmodel.StudioViewModel
import androidx.compose.ui.platform.LocalContext
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase calls.
        configureAppCheck(this, intent)

        // STEP 2: Full-bleed edge-to-edge studio UI.
        enableEdgeToEdge()
        setContent {
            AudioVerseTheme {
                AudioVerseRoot()
            }
        }
    }
}

@Composable
private fun AudioVerseRoot() {
    val context = LocalContext.current
    val firebaseReady = FirebaseApp.getApps(context).isNotEmpty()
    if (!firebaseReady) {
        AuthScreen(onAuthSuccess = {})
        return
    }
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            val studioViewModel: StudioViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        } as Application
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        StudioViewModel(
                            app = app,
                            db = db,
                            currentUserId = user.uid,
                            userEmail = user.email.orEmpty(),
                            userDisplayName = user.displayName ?: user.email?.substringBefore('@') ?: "Creator",
                            userPhotoUrl = user.photoUrl?.toString()
                        )
                    }
                }
            )
            MainApp(viewModel = studioViewModel)
        }
    }
}
