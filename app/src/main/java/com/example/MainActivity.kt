package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.ai.configureAppCheck
import com.example.data.PendingRegistration
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HrmsAppShell
import com.example.ui.theme.PeopleDeskTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            PeopleDeskTheme {
                PeopleDeskAppRoot()
            }
        }
    }
}

@Composable
fun PeopleDeskAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var pendingRegistration by remember { mutableStateOf<PendingRegistration?>(null) }
    var hasSignedOutThisSession by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            allowAutoSignIn = !hasSignedOutThisSession,
            onAuthSuccess = { registration ->
                pendingRegistration = registration
                hasSignedOutThisSession = false
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        key(user.uid) {
            HrmsAppShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: "HR Manager",
                userEmail = user.email ?: "",
                pendingRegistration = pendingRegistration,
                onRegistrationConsumed = { pendingRegistration = null },
                onSignedOut = {
                    pendingRegistration = null
                    hasSignedOutThisSession = true
                }
            )
        }
    }
}
