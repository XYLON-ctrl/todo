package com.xylon.todo.core.common

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException

class TodoResultTest {

    @Test
    fun `map transforms success payload`() {
        val result = TodoResult.Success(2).map { it * 3 }
        assertEquals(TodoResult.Success(6), result)
    }

    @Test
    fun `map keeps failure untouched`() {
        val result: TodoResult<Int> = TodoResult.Failure(AppError.Network)
        assertEquals(TodoResult.Failure(AppError.Network), result.map { it * 3 })
    }

    @Test
    fun `todoRunCatching captures mapped error`() {
        val result = todoRunCatching<Int> { throw SocketTimeoutException("timeout") }
        assertEquals(TodoResult.Failure(AppError.Network), result)
    }

    @Test
    fun `todoRunCatching rethrows cancellation`() = runTest {
        var propagated = false
        try {
            todoRunCatching<Int> { throw CancellationException("cancelled") }
        } catch (expected: CancellationException) {
            propagated = true
        }
        assertTrue("CancellationException must not be swallowed", propagated)
    }

    @Test
    fun `errorOrNull returns null for success`() {
        assertNull(TodoResult.Success("ok").errorOrNull())
    }
}
