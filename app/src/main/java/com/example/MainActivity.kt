package com.example

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.AuthScreen
import com.example.data.AdminConfig
import com.example.data.AdminRepository
import com.example.model.BannedUserRecord
import com.example.ui.screens.BannedUserScreen
import com.example.ui.screens.CourierAppScaffold
import com.example.ui.theme.KuryeDefteriTheme
import com.example.util.CourierAnalytics
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch

private sealed interface BanCheckState {
    data object Checking : BanCheckState
    data object Allowed : BanCheckState
    data class Banned(val record: BannedUserRecord) : BanCheckState
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KuryeDefteriTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val auth = remember { Firebase.auth }
    val context = LocalContext.current
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = auth.currentUser
            }
        )
    } else {
        key(user.uid) {
            val isVerifiedAdmin = AdminConfig.isVerifiedAdmin(user)
            val adminRepository = remember(context) {
                val db = FirebaseFirestore.getInstance(
                    context.applicationContext.getString(R.string.firestore_database_id)
                )
                AdminRepository(db, auth)
            }

            var banState by remember(user.uid, isVerifiedAdmin) {
                mutableStateOf<BanCheckState>(
                    if (isVerifiedAdmin) BanCheckState.Allowed else BanCheckState.Checking
                )
            }

            if (!isVerifiedAdmin) {
                LaunchedEffect(user.uid) {
                    adminRepository.observeBanStatus(user.uid)
                        .catch { error ->
                            if (error is CancellationException) throw error
                            Log.w("MainActivity", "Ban status check error", error)
                            banState = BanCheckState.Allowed
                        }
                        .collect { banRecord ->
                            banState = if (banRecord != null) {
                                BanCheckState.Banned(banRecord)
                            } else {
                                BanCheckState.Allowed
                            }
                        }
                }
            }

            LaunchedEffect(user.uid, banState) {
                if (banState is BanCheckState.Allowed) {
                    val publicName = CourierAnalytics.formatPublicDisplayName(
                        rawName = user.displayName,
                        fallbackUid = user.uid,
                    )
                    adminRepository.registerUserDirectory(
                        displayName = publicName,
                        email = user.email.orEmpty(),
                    ).onFailure { err ->
                        Log.w("MainActivity", "Directory registration failed", err)
                    }
                }
            }

            when (val currentBan = banState) {
                BanCheckState.Checking -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Hesap durumu kontrol ediliyor...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                is BanCheckState.Banned -> {
                    BannedUserScreen(
                        banRecord = currentBan.record,
                        userEmail = user.email,
                    )
                }

                BanCheckState.Allowed -> {
                    CourierAppScaffold(
                        currentUserId = user.uid,
                        userEmail = user.email,
                        userName = user.displayName,
                        isVerifiedAdmin = isVerifiedAdmin,
                    )
                }
            }
        }
    }
}
