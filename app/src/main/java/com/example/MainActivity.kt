package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.auth.signOut
import com.example.data.repository.MusicSearchRepository
import com.example.data.repository.RoomRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.RoomScreen
import com.example.ui.theme.BhonduMusicTheme
import com.example.ui.viewmodel.LobbyViewModel
import com.example.ui.viewmodel.RoomViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.serialization.Serializable

@Serializable
data object LobbyRoute

@Serializable
data class RoomRoute(val roomCode: String)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    setContent {
      BhonduMusicTheme(darkTheme = true) {
        BhonduAppContent()
      }
    }
  }
}

@Composable
fun BhonduAppContent() {
  var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
    Firebase.auth.addAuthStateListener(listener)
    onDispose { Firebase.auth.removeAuthStateListener(listener) }
  }

  val user = currentUser
  if (user == null) {
    AuthScreen(
      onAuthSuccess = { currentUser = Firebase.auth.currentUser },
    )
  } else {
    key(user.uid) {
      AuthenticatedAppNavigation(user = user)
    }
  }
}

@Composable
private fun AuthenticatedAppNavigation(user: FirebaseUser) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val navController = rememberNavController()
  val searchRepository = remember { MusicSearchRepository() }

  // Ensure signed-in profile exists in Firestore
  LaunchedEffect(user.uid) {
    val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
    RoomRepository(db).ensureUserProfile(user)
  }

  val displayName =
    user.displayName?.trim()?.takeIf { it.isNotBlank() }
      ?: user.email?.substringBefore('@')?.takeIf { it.isNotBlank() }
      ?: "Listener"

  NavHost(
    navController = navController,
    startDestination = LobbyRoute,
  ) {
    composable<LobbyRoute> {
      val lobbyViewModel: LobbyViewModel =
        viewModel(
          key = "lobby_${user.uid}",
          factory =
            viewModelFactory {
              initializer {
                val app =
                  checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                  }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LobbyViewModel(
                  roomRepository = RoomRepository(db),
                  musicSearchRepository = searchRepository,
                  currentUserId = user.uid,
                )
              }
            },
        )

      LobbyScreen(
        viewModel = lobbyViewModel,
        userDisplayName = displayName,
        onOpenRoom = { roomCode -> navController.navigate(RoomRoute(roomCode)) },
        onSignOut = {
          signOut(
            credentialManager = credentialManager,
            scope = scope,
          )
        },
      )
    }

    composable<RoomRoute> { backStackEntry ->
      val route = backStackEntry.toRoute<RoomRoute>()
      val roomViewModel: RoomViewModel =
        viewModel(
          key = "room_${user.uid}_${route.roomCode}",
          factory =
            viewModelFactory {
              initializer {
                val app =
                  checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                  }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RoomViewModel(
                  appContext = app,
                  roomRepository = RoomRepository(db),
                  musicSearchRepository = searchRepository,
                  roomCode = route.roomCode,
                  currentUserId = user.uid,
                )
              }
            },
        )

      RoomScreen(
        viewModel = roomViewModel,
        currentUserId = user.uid,
        onNavigateBack = { navController.popBackStack() },
      )
    }
  }
}
