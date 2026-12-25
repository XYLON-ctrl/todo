package com.xylon.todo.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.xylon.todo.R
import com.xylon.todo.core.ui.component.TodoMessageKind
import com.xylon.todo.core.ui.component.TodoSnackbarHost
import com.xylon.todo.core.ui.component.showTodoMessage
import com.xylon.todo.feature.auth.AuthViewModels
import com.xylon.todo.feature.auth.HiltAuthViewModels
import com.xylon.todo.feature.auth.checkemail.CheckEmailScreen
import com.xylon.todo.feature.auth.login.LoginScreen
import com.xylon.todo.feature.auth.register.RegisterEvent
import com.xylon.todo.feature.auth.register.RegisterScreen

/**
 * Destinations available while signed out. Login is the only start destination, and every other
 * screen returns here, so the auth back stack is always one level deep and never contains a
 * signed-in destination.
 */
@Composable
fun AuthNavHost(
    modifier: Modifier = Modifier,
    sessionExpired: Boolean = false,
    navController: NavHostController = rememberNavController(),
    viewModels: AuthViewModels = HiltAuthViewModels(),
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val expiredMessage = stringResource(R.string.auth_session_expired)

    // One-shot: fires when the gate reports an expired session, not on every recomposition.
    LaunchedEffect(sessionExpired) {
        if (sessionExpired) {
            snackbarHostState.showTodoMessage(expiredMessage, TodoMessageKind.Error)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = LoginRoute,
            modifier = Modifier.fillMaxSize(),
        ) {
            composable<LoginRoute> {
                val viewModel = viewModels.login()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                LoginScreen(
                    uiState = uiState,
                    onEmailChange = viewModel::onEmailChange,
                    onPasswordChange = viewModel::onPasswordChange,
                    onTogglePasswordVisibility = viewModel::onTogglePasswordVisibility,
                    onSubmit = viewModel::submit,
                    onCreateAccount = {
                        navController.navigate(RegisterRoute) { launchSingleTop = true }
                    },
                    events = viewModel.events,
                )
            }

            composable<RegisterRoute> {
                val viewModel = viewModels.register()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(viewModel) {
                    viewModel.events.collect { event ->
                        when (event) {
                            is RegisterEvent.ConfirmationSent -> navController.navigate(
                                CheckEmailRoute(event.email),
                            ) {
                                // Register is replaced, so back from the confirmation screen
                                // lands on login rather than a form with wiped fields.
                                popUpTo<LoginRoute>()
                                launchSingleTop = true
                            }
                        }
                    }
                }

                RegisterScreen(
                    uiState = uiState,
                    onEmailChange = viewModel::onEmailChange,
                    onPasswordChange = viewModel::onPasswordChange,
                    onConfirmPasswordChange = viewModel::onConfirmPasswordChange,
                    onDisplayNameChange = viewModel::onDisplayNameChange,
                    onTogglePasswordVisibility = viewModel::onTogglePasswordVisibility,
                    onToggleConfirmPasswordVisibility = viewModel::onToggleConfirmPasswordVisibility,
                    onSubmit = viewModel::submit,
                    onSignIn = { navController.popBackStack<LoginRoute>(inclusive = false) },
                )
            }

            composable<CheckEmailRoute> { entry ->
                val route: CheckEmailRoute = entry.toRoute()
                CheckEmailScreen(
                    email = route.email,
                    onBackToSignIn = {
                        if (!navController.popBackStack<LoginRoute>(inclusive = false)) {
                            navController.navigate(LoginRoute) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    },
                )
            }
        }

        TodoSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
