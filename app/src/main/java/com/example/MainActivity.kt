package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.remote.authStateFlow
import com.example.ui.VerveAuthenticatedShell
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.VerveTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VerveAppRoot()
        }
    }
}

@Composable
fun VerveAppRoot() {
    val auth = remember { Firebase.auth }
    val currentUser by remember(auth) { auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        VerveTheme {
            AuthScreen(
                onAuthSuccess = { /* AuthStateListener updates currentUser reactively */ }
            )
        }
    } else {
        key(user.uid) {
            VerveAuthenticatedShell(
                currentUserId = user.uid,
                firebaseUser = user
            )
        }
    }
}
