package com.xylon.todo.core.model

import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskTest {

    private val now = Instant.parse("2026-03-15T12:00:00Z")
    private val utc = TimeZone.UTC

    private fun task(
        status: TaskStatus = TaskStatus.Open,
        dueAt: Instant? = null,
        priority: Priority = Priority.None,
        title: String = "Write plan",
    ) = Task(id = "t1", title = title, status = status, dueAt = dueAt, priority = priority)

    @Test
    fun `open task past due date is overdue`() {
        assertTrue(task(dueAt = Instant.parse("2026-03-14T09:00:00Z")).isOverdue(now))
    }

    @Test
    fun `completed task is never overdue`() {
        val done = task(
            status = TaskStatus.Done,
            dueAt = Instant.parse("2026-03-14T09:00:00Z"),
        )
        assertFalse(done.isOverdue(now))
    }

    @Test
    fun `task due in the future is not overdue`() {
        assertFalse(task(dueAt = Instant.parse("2026-03-16T09:00:00Z")).isOverdue(now))
    }

    @Test
    fun `task without a due date is not overdue`() {
        assertFalse(task().isOverdue(now))
    }

    @Test
    fun `due date is evaluated in the user time zone`() {
        // 2026-03-15T02:00Z is still 2026-03-14 in Los Angeles (UTC-7/-8).
        val lateNight = task(dueAt = Instant.parse("2026-03-15T02:00:00Z"))
        assertEquals(
            "2026-03-15",
            lateNight.dueDate(TimeZone.UTC)?.toString(),
        )
        assertEquals(
            "2026-03-14",
            lateNight.dueDate(TimeZone.of("America/Los_Angeles"))?.toString(),
        )
    }

    @Test
    fun `due today compares local dates, not instants`() {
        val dueTonight = task(dueAt = Instant.parse("2026-03-16T04:00:00Z"))
        assertTrue(dueTonight.isDueToday(now, TimeZone.of("America/Los_Angeles")))
        assertFalse(dueTonight.isDueToday(now, TimeZone.UTC))
    }

    @Test
    fun `priority levels are ordered and stable`() {
        val sorted = Priority.entries.sortedByDescending { it.level }
        assertEquals(
            listOf(Priority.Urgent, Priority.High, Priority.Medium, Priority.Low, Priority.None),
            sorted,
        )
        assertEquals(Priority.High, Priority.fromLevel(3))
        assertEquals(Priority.None, Priority.fromLevel(99))
    }
}
