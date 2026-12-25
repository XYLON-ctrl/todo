package com.xylon.todo.core.auth.di

import javax.inject.Qualifier

/** Process-wide scope for work that must outlive a screen, such as session refresh. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AuthScope
