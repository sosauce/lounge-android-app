@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.app

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sosauce.lounge.R
import com.sosauce.lounge.app.navigation.Navigation
import com.sosauce.lounge.app.navigation.Screen
import com.sosauce.lounge.core.session.LocalSession
import com.sosauce.lounge.core.session.Session
import com.sosauce.lounge.core.session.SessionStore
import com.sosauce.lounge.core.ui.LoungeTheme
import com.sosauce.lounge.features.login.LoginScreen
import kotlinx.coroutines.flow.map
import org.koin.android.ext.android.inject
import org.koin.compose.viewmodel.koinViewModel

private sealed interface SignInState {
    data object Loading : SignInState
    data object SignedOut : SignInState
    data class SignedIn(val session: Session) : SignInState
}

class MainActivity : ComponentActivity() {
    private val sessionStore by inject<SessionStore>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val sharedUris = intent.sharedUris()
        val signInStates = sessionStore.session.map { session ->
            if (session == null) SignInState.SignedOut else SignInState.SignedIn(session)
        }

        setContent {
            val signInState by remember { signInStates }.collectAsStateWithLifecycle(SignInState.Loading)
            LoungeTheme {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    AnimatedContent(
                        targetState = signInState,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        contentKey = { it.javaClass.name }
                    ) { state ->
                        when (state) {
                            SignInState.Loading -> Unit
                            SignInState.SignedOut -> LoginScreen(koinViewModel())
                            is SignInState.SignedIn -> CompositionLocalProvider(LocalSession provides state.session) {
                                Navigation(
                                    startScreen = if (sharedUris.isEmpty()) {
                                        Screen.Folder()
                                    } else {
                                        Screen.FolderPicker(urisToUpload = sharedUris)
                                    },
                                    onShared = { finishSharing(sharedUris.size) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun finishSharing(count: Int) {
        Toast.makeText(
            this,
            resources.getQuantityString(R.plurals.uploading, count, count),
            Toast.LENGTH_SHORT
        ).show()
        finish()
    }

    private fun Intent.sharedUris(): List<String> {
        val uris = when (action) {
            Intent.ACTION_SEND ->
                listOfNotNull(IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java))

            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(this, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()

            else -> emptyList()
        }
        return uris.filter { it.scheme == "content" }.map { it.toString() }
    }
}
