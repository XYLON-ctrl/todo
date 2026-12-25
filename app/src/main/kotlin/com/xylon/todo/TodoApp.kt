package com.xylon.todo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xylon.todo.core.ui.theme.TodoTheme
import com.xylon.todo.feature.auth.AuthGate
import com.xylon.todo.feature.auth.AuthGateViewModel

/**
 * Application root: theme plus the authentication gate. Everything below this point is chosen
 * from a single `AuthState`, so there is no second answer to "is the user signed in?".
 */
@Composable
fun TodoApp(viewModel: AuthGateViewModel = hiltViewModel()) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    TodoTheme {
        AuthGate(authState = authState)
    }
}
