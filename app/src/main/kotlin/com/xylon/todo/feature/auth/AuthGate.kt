package com.xylon.todo.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.xylon.todo.core.auth.auth.AuthState
import com.xylon.todo.core.ui.R as UiR
import com.xylon.todo.core.ui.component.auth.AuthBrandMark
import com.xylon.todo.core.ui.theme.TodoTheme
import com.xylon.todo.navigation.AppNavHost
import com.xylon.todo.navigation.AuthNavHost

/**
 * Single decision point for what the app shows.
 *
 * The signed-in and signed-out trees are *different* navigation hosts, and switching happens by
 * recomposition rather than by a `navigate` call. An authenticated user therefore has no login
 * destination anywhere in the back stack, so system back can never return them to the form.
 */
@Composable
fun AuthGate(
    authState: AuthState,
    modifier: Modifier = Modifier,
    viewModels: AuthViewModels = HiltAuthViewModels(),
) {
    when (authState) {
        AuthState.Initializing -> AuthLoadingScreen(modifier = modifier)

        AuthState.Unauthenticated -> AuthNavHost(modifier = modifier, viewModels = viewModels)

        is AuthState.SessionExpired -> AuthNavHost(
            modifier = modifier,
            sessionExpired = true,
            viewModels = viewModels,
        )

        is AuthState.Authenticated -> AppNavHost(modifier = modifier, viewModels = viewModels)
    }
}

/**
 * Shown only while the stored session is being read and refreshed. Rendering the login form here
 * would make a returning user see a flash of "signed out" and possibly type a password for an
 * account that is already signed in.
 */
@Composable
private fun AuthLoadingScreen(modifier: Modifier = Modifier) {
    val loading = stringResource(UiR.string.todo_loading)
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = loading },
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AuthBrandMark(modifier = Modifier.fillMaxWidth(0.5f))
            Spacer(Modifier.height(TodoTheme.spacing.xxl))
            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
        }
    }
}
