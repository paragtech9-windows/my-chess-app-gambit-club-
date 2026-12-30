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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.ChessRepository
import com.example.data.signOutUser
import com.example.ui.auth.AuthScreen
import com.example.ui.game.GameScreen
import com.example.ui.game.GameViewModel
import com.example.ui.lobby.LobbyScreen
import com.example.ui.lobby.LobbyViewModel
import com.example.ui.theme.GambitClubTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_LOBBY = "lobby"
private const val ROUTE_PASS_AND_PLAY = "pass_and_play"
private const val ROUTE_ONLINE_GAME = "online_game/{roomCode}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GambitClubTheme(darkTheme = true) {
                GambitClubApp()
            }
        }
    }
}

@Composable
private fun GambitClubApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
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
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        // Key by uid so signing out or switching accounts cleanly tears down all listeners and ViewModels
        key(uid) {
            AuthenticatedNavGraph(
                currentUserId = uid,
                onSignOut = {
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope,
                        onComplete = { currentUser = null }
                    )
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedNavGraph(
    currentUserId: String,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = ROUTE_LOBBY
    ) {
        composable(ROUTE_LOBBY) {
            val lobbyViewModel: LobbyViewModel = viewModel(
                key = "lobby_$currentUserId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        LobbyViewModel(ChessRepository(db), currentUserId)
                    }
                }
            )
            LobbyScreen(
                viewModel = lobbyViewModel,
                onOpenOnlineGame = { code ->
                    navController.navigate("online_game/$code") {
                        launchSingleTop = true
                    }
                },
                onOpenPassAndPlay = {
                    navController.navigate(ROUTE_PASS_AND_PLAY) {
                        launchSingleTop = true
                    }
                },
                onSignOut = onSignOut
            )
        }

        composable(ROUTE_PASS_AND_PLAY) {
            val gameViewModel: GameViewModel = viewModel(
                key = "local_game_$currentUserId",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        GameViewModel(ChessRepository(db), currentUserId, roomCode = null)
                    }
                }
            )
            GameScreen(
                viewModel = gameViewModel,
                onBack = { navController.popBackStack() },
                onOpenRematch = {}
            )
        }

        composable(
            route = ROUTE_ONLINE_GAME,
            arguments = listOf(navArgument("roomCode") { type = NavType.StringType })
        ) { backStackEntry ->
            val roomCode = backStackEntry.arguments?.getString("roomCode").orEmpty()
            val gameViewModel: GameViewModel = viewModel(
                key = "game_${currentUserId}_$roomCode",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        GameViewModel(ChessRepository(db), currentUserId, roomCode = roomCode)
                    }
                }
            )
            GameScreen(
                viewModel = gameViewModel,
                onBack = { navController.popBackStack() },
                onOpenRematch = { nextCode ->
                    navController.navigate("online_game/$nextCode") {
                        popUpTo(ROUTE_LOBBY) { inclusive = false }
                        launchSingleTop = true
                    }
                }
            )
        }
    }
}
