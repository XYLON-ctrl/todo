package com.xylon.todo.core.auth.session

import java.io.IOException

/**
 * The stored session cannot be reached right now: a failed file read/write, a busy Keystore, a
 * locked device. Unlike corruption this is expected to be temporary, so the stored ciphertext is
 * kept and the caller simply behaves as signed out for this launch.
 */
class SessionStorageException(
    message: String,
    cause: Throwable? = null,
) : IOException(message, cause)
