package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.data.GuestPilotStore
import com.example.data.PilotRepository
import com.example.data.PilotSessionController
import com.example.ui.AuthScreen
import com.example.ui.GameScreen
import com.example.ui.GuestPilotViewModel
import com.example.ui.HangarScreen
import com.example.ui.PilotViewModel
import com.example.ui.theme.AstroDriftTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            AstroDriftTheme {
                AstroDriftApp()
            }
        }
    }
}

private enum class AstroDestination {
    HANGAR,
    GAME
}

@Composable
fun AstroDriftApp(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    var isGuestMode by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(currentUser?.uid) {
        if (currentUser != null) {
            isGuestMode = false
        }
    }

    val user = currentUser
    when {
        user != null -> {
            key(user.uid) {
                val viewModel: PilotViewModel = viewModel(
                    key = user.uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId)
                            PilotViewModel(
                                repository = PilotRepository(db = db),
                                currentUserId = user.uid,
                                displayName = user.displayName
                            )
                        }
                    }
                )
                AstroSessionContent(
                    controller = viewModel,
                    fallbackDisplayName = user.displayName
                )
            }
        }
        isGuestMode -> {
            key("guest_local") {
                val guestViewModel: GuestPilotViewModel = viewModel(
                    key = "guest_local",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            GuestPilotViewModel(GuestPilotStore(app))
                        }
                    }
                )
                AstroSessionContent(
                    controller = guestViewModel,
                    fallbackDisplayName = null
                )
            }
        }
        else -> {
            AuthScreen(
                onAuthSuccess = { isGuestMode = false },
                onPlayAsGuest = { isGuestMode = true }
            )
        }
    }
}

@Composable
private fun AstroSessionContent(
    controller: PilotSessionController,
    fallbackDisplayName: String?
) {
    var destination by rememberSaveable { mutableStateOf(AstroDestination.HANGAR) }

    when (destination) {
        AstroDestination.HANGAR -> {
            HangarScreen(
                viewModel = controller,
                fallbackDisplayName = fallbackDisplayName,
                onLaunchMission = { destination = AstroDestination.GAME }
            )
        }
        AstroDestination.GAME -> {
            GameScreen(
                viewModel = controller,
                onExitToHangar = { destination = AstroDestination.HANGAR }
            )
        }
    }
}
