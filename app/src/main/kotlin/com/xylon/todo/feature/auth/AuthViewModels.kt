package com.xylon.todo.feature.auth

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.xylon.todo.feature.auth.account.AccountViewModel
import com.xylon.todo.feature.auth.login.LoginViewModel
import com.xylon.todo.feature.auth.register.RegisterViewModel

/**
 * How destinations obtain their ViewModel.
 *
 * Production uses [HiltAuthViewModels], which is a one-line delegation to `hiltViewModel()`.
 * Tests supply the real screens and ViewModels wired to a fake repository, so the navigation
 * graph itself (routes, pop behaviour, back handling) runs under test instead of being
 * duplicated in a test-only copy.
 */
interface AuthViewModels {

    @Composable
    fun login(): LoginViewModel

    @Composable
    fun register(): RegisterViewModel

    @Composable
    fun account(): AccountViewModel
}

class HiltAuthViewModels : AuthViewModels {

    @Composable
    override fun login(): LoginViewModel = hiltViewModel()

    @Composable
    override fun register(): RegisterViewModel = hiltViewModel()

    @Composable
    override fun account(): AccountViewModel = hiltViewModel()
}
