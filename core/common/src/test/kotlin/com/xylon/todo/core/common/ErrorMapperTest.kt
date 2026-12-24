package com.xylon.todo.core.common

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class ErrorMapperTest {

    @Test
    fun `timeout becomes network error`() {
        assertEquals(AppError.Network, ErrorMapper.map(java.net.SocketTimeoutException()))
    }

    @Test
    fun `io failure becomes network error`() {
        assertEquals(AppError.Network, ErrorMapper.map(IOException("offline")))
    }

    @Test
    fun `unknown throwable does not leak details`() {
        val mapped = ErrorMapper.map(IllegalStateException("secret internal state"))
        assertEquals(AppError.Unknown, mapped)
    }

    @Test
    fun `http statuses map to expected domain errors`() {
        assertEquals(AppError.Unauthorized, ErrorMapper.mapHttpStatus(401))
        assertEquals(AppError.Forbidden, ErrorMapper.mapHttpStatus(403))
        assertEquals(AppError.NotFound, ErrorMapper.mapHttpStatus(404))
        assertEquals(AppError.Conflict, ErrorMapper.mapHttpStatus(409))
        assertEquals(AppError.Server(503), ErrorMapper.mapHttpStatus(503))
    }

    @Test
    fun `only retryable errors advertise retry`() {
        assertEquals(false, AppError.Unauthorized.retryable)
        assertEquals(false, AppError.Validation().retryable)
        assertEquals(true, AppError.Network.retryable)
        assertEquals(true, AppError.Conflict.retryable)
    }
}
