package com.xylon.todo.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.xylon.todo.BuildConfig
import com.xylon.todo.R
import com.xylon.todo.catalog.DesignSystemScreen
import com.xylon.todo.core.ui.component.TodoMessageKind
import com.xylon.todo.core.ui.component.TodoSnackbarHost
import com.xylon.todo.core.ui.component.showTodoMessage
import com.xylon.todo.feature.auth.AuthViewModels
import com.xylon.todo.feature.auth.HiltAuthViewModels
import com.xylon.todo.feature.auth.account.AccountEvent
import com.xylon.todo.feature.auth.account.AccountScreen

/**
 * Destinations available while signed in. The design-system catalog is registered only when
 * `BuildConfig.DEBUG` is true, so the code path does not exist in a release build at all.
 */
@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    viewModels: AuthViewModels = HiltAuthViewModels(),
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val signOutFailedMessage = stringResource(R.string.auth_sign_out_failed)

    NavHost(
        navController = navController,
        startDestination = AccountRoute,
        modifier = modifier.fillMaxSize(),
    ) {
            composable<AccountRoute> {
                val viewModel = viewModels.account()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(viewModel) {
                    viewModel.events.collect { event ->
                        when (event) {
                            is AccountEvent.SignOutFailed -> snackbarHostState.showTodoMessage(
                                message = signOutFailedMessage,
                                kind = TodoMessageKind.Error,
                            )
                        }
                    }
                }

                AccountScreen(
                    uiState = uiState,
                    onSignOut = viewModel::signOut,
                    onOpenCatalog = if (BuildConfig.DEBUG) {
                        { navController.navigate(DesignSystemRoute) { launchSingleTop = true } }
                    } else {
                        null
                    },
                    snackbarHost = { TodoSnackbarHost(hostState = snackbarHostState) },
                )
            }

            if (BuildConfig.DEBUG) {
                composable<DesignSystemRoute> {
                    DesignSystemScreen(onBack = { navController.popBackStack() })
                }
            }
        }
}
