package com.xylon.todo.core.auth.session

/**
 * Thrown by [KeystoreSessionManager.loadSession] when nothing usable is stored. Extends
 * [IllegalStateException] to match the SDK's own session managers.
 */
class NoStoredSessionException : IllegalStateException("No session stored")
