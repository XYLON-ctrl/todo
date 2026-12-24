package com.xylon.todo.core.model

import kotlin.time.Instant
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskFilterTest {

    private val categoryA = "cat-a"
    private val categoryB = "cat-b"

    private val openTask = Task(id = "1", title = "Buy milk", categoryId = categoryA)
    private val doneTask = Task(id = "2", title = "Ship release", status = TaskStatus.Done)
    private val urgentTask = Task(
        id = "3",
        title = "Pay invoice",
        priority = Priority.Urgent,
        categoryId = categoryB,
        notes = "bank transfer",
        dueAt = Instant.parse("2026-03-20T10:00:00Z"),
    )
    private val archivedTask = Task(id = "4", title = "Old", status = TaskStatus.Archived)

    @Test
    fun `active filter hides completed and archived tasks`() {
        val filter = TaskFilter()
        assertTrue(filter.matches(openTask))
        assertFalse(filter.matches(doneTask))
        assertFalse(filter.matches(archivedTask))
    }

    @Test
    fun `completed filter shows only done tasks`() {
        val filter = TaskFilter(status = TaskFilter.StatusFilter.Completed)
        assertTrue(filter.matches(doneTask))
        assertFalse(filter.matches(openTask))
    }

    @Test
    fun `category filter is inclusive over selected categories`() {
        val filter = TaskFilter(
            status = TaskFilter.StatusFilter.All,
            categoryIds = setOf(categoryA, categoryB),
        )
        assertTrue(filter.matches(openTask))
        assertTrue(filter.matches(urgentTask))
        assertFalse(filter.matches(doneTask))
    }

    @Test
    fun `priority filter matches exact priority only`() {
        val filter = TaskFilter(status = TaskFilter.StatusFilter.All, priorities = setOf(Priority.Urgent))
        assertTrue(filter.matches(urgentTask))
        assertFalse(filter.matches(openTask))
    }

    @Test
    fun `query searches title and notes case-insensitively`() {
        assertTrue(TaskFilter(status = TaskFilter.StatusFilter.All, query = "MILK").matches(openTask))
        assertTrue(TaskFilter(status = TaskFilter.StatusFilter.All, query = "bank").matches(urgentTask))
        assertFalse(TaskFilter(status = TaskFilter.StatusFilter.All, query = "gym").matches(openTask))
    }

    @Test
    fun `dueBefore excludes tasks without a due date`() {
        val filter = TaskFilter(
            status = TaskFilter.StatusFilter.All,
            dueBefore = Instant.parse("2026-03-25T00:00:00Z"),
        )
        assertTrue(filter.matches(urgentTask))
        assertFalse(filter.matches(openTask))
    }

    @Test
    fun `empty filter reports itself as empty`() {
        assertTrue(TaskFilter(status = TaskFilter.StatusFilter.All).isEmpty)
        assertFalse(TaskFilter().isEmpty)
    }
}
