package com.elmtrackr.app.domain.orbit

import com.elmtrackr.app.domain.model.CompensationSource
import com.elmtrackr.app.domain.model.Task
import com.elmtrackr.app.domain.orbit.OrbitFixtures.fact
import com.elmtrackr.app.domain.orbit.OrbitFixtures.flatProfile
import com.elmtrackr.app.domain.orbit.OrbitFixtures.israeliProfile
import com.elmtrackr.app.domain.orbit.OrbitFixtures.shift
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Card 5: the year's tasks by hours, or its jobs for someone who has more than one. */
class OrbitTopTasksTest {

    private fun task(id: String, name: String, icon: String = "☕", color: String? = "#5B4DF2") =
        Task(id = id, userId = OrbitFixtures.USER, name = name, icon = icon, color = color, hourlyRate = 0.0)

    private fun onTask(
        id: String,
        date: String,
        minutes: Int,
        taskId: String? = null,
        taskName: String? = null,
        taskIcon: String? = null,
        profileId: String? = "job-il",
    ) = fact(
        id, date, minutes = minutes, profileId = profileId,
        shift = shift(id, date, minutes = minutes, profileId = profileId, taskId = taskId, taskName = taskName, taskIcon = taskIcon),
    )

    // ── Tasks ─────────────────────────────────────────────────────────────────

    @Test
    fun `tasks are ranked by worked minutes`() {
        val facts = listOf(
            onTask("a", "2026-03-02", 300, taskId = "bar"),
            onTask("b", "2026-03-03", 480, taskId = "floor"),
            onTask("c", "2026-03-04", 240, taskId = "bar"),
            onTask("d", "2026-03-05", 480),
        )
        val tasks = listOf(task("bar", "Bar"), task("floor", "Floor", icon = "🧹", color = null))

        val ranked = OrbitMetrics.rankedTasks(facts, tasks)

        assertEquals(
            listOf(
                OrbitRankedEntry("bar", "Bar", "☕", "#5B4DF2", workedMinutes = 540, shiftCount = 2),
                OrbitRankedEntry("floor", "Floor", "🧹", null, workedMinutes = 480, shiftCount = 1),
            ),
            ranked,
        )
    }

    @Test
    fun `a deleted task is named as its latest shift remembered it`() {
        val facts = listOf(
            onTask("a", "2026-03-02", 300, taskId = "gone", taskName = "Barista", taskIcon = "☕"),
            onTask("b", "2026-06-02", 300, taskId = "gone", taskName = "Head barista", taskIcon = "⭐"),
        )

        val entry = OrbitMetrics.rankedTasks(facts, tasks = emptyList()).single()

        assertEquals("Head barista", entry.name)
        assertEquals("⭐", entry.icon)
        assertNull("only a live task has a colour; the UI falls back", entry.color)
    }

    @Test
    fun `shifts with a name and no id are grouped by that name`() {
        val facts = listOf(
            onTask("a", "2026-03-02", 300, taskName = "Deliveries"),
            onTask("b", "2026-03-03", 300, taskName = " deliveries "),
            onTask("c", "2026-03-04", 300, taskName = "   "),
        )

        val ranked = OrbitMetrics.rankedTasks(facts, emptyList())

        assertEquals(1, ranked.size)
        assertEquals(600, ranked.single().workedMinutes)
    }

    @Test
    fun `one task is not a ranking`() {
        val facts = listOf(
            onTask("a", "2026-03-02", 300, taskId = "bar"),
            onTask("b", "2026-03-03", 480),
        )
        val jobs = OrbitMetrics.jobs(facts, listOf(israeliProfile()))

        assertNull(OrbitMetrics.topTasks(facts, listOf(task("bar", "Bar")), jobs))
    }

    @Test
    fun `at most five are shown`() {
        val facts = (1..7).map { onTask("s$it", "2026-03-%02d".format(it), 60 * it, taskId = "t$it") }
        val tasks = (1..7).map { task("t$it", "Task $it") }
        val jobs = OrbitMetrics.jobs(facts, listOf(israeliProfile()))

        val card = OrbitMetrics.topTasks(facts, tasks, jobs)!!

        assertEquals(OrbitRankingMode.TASKS, card.mode)
        assertEquals(listOf("Task 7", "Task 6", "Task 5", "Task 4", "Task 3"), card.entries.map { it.name })
    }

    // ── Jobs ──────────────────────────────────────────────────────────────────

    private val cafe = israeliProfile("cafe", name = "Café", color = "#D0405A", icon = "☕")
    private val bar = flatProfile("bar", name = "Bar")
    private val studio = flatProfile("studio", name = "Studio")

    @Test
    fun `two jobs with a real share each switch the card to jobs`() {
        val facts = listOf(
            onTask("a", "2026-03-02", 4200, taskId = "x", profileId = "cafe"),
            onTask("b", "2026-03-03", 600, taskId = "y", profileId = "bar"),
        )
        val jobs = OrbitMetrics.jobs(facts, listOf(cafe, bar))

        val card = OrbitMetrics.topTasks(facts, listOf(task("x", "X"), task("y", "Y")), jobs)!!

        assertEquals(OrbitRankingMode.JOBS, card.mode)
        assertEquals(
            listOf(
                OrbitRankedEntry("cafe", "Café", "☕", "#D0405A", workedMinutes = 4200, shiftCount = 1),
                OrbitRankedEntry("bar", "Bar", null, null, workedMinutes = 600, shiftCount = 1),
            ),
            card.entries,
        )
        assertEquals(0.875, jobs.first().share, 1e-9)
    }

    @Test
    fun `a second job under ten percent leaves the card on tasks`() {
        // 9 hours of 100 is nine percent.
        val facts = listOf(
            onTask("a", "2026-03-02", 91 * 60, taskId = "x", profileId = "cafe"),
            onTask("b", "2026-03-03", 9 * 60, taskId = "y", profileId = "bar"),
        )
        val jobs = OrbitMetrics.jobs(facts, listOf(cafe, bar))

        assertFalse(OrbitMetrics.jobsModeActive(jobs))
        assertEquals(
            OrbitRankingMode.TASKS,
            OrbitMetrics.topTasks(facts, listOf(task("x", "X"), task("y", "Y")), jobs)!!.mode,
        )
    }

    @Test
    fun `exactly ten percent is enough`() {
        val facts = listOf(
            onTask("a", "2026-03-02", 90 * 60, profileId = "cafe"),
            onTask("b", "2026-03-03", 10 * 60, profileId = "bar"),
        )

        assertTrue(OrbitMetrics.jobsModeActive(OrbitMetrics.jobs(facts, listOf(cafe, bar))))
    }

    @Test
    fun `project time is neither a job nor part of the total the shares are of`() {
        val project = shift("p", "2026-03-04", minutes = 6000, source = CompensationSource.PROJECT)
        val facts = listOf(
            onTask("a", "2026-03-02", 900, profileId = "cafe"),
            onTask("b", "2026-03-03", 100, profileId = "bar"),
            fact("p", "2026-03-04", minutes = 6000, shift = project),
        )

        val jobs = OrbitMetrics.jobs(facts, listOf(cafe, bar))

        assertEquals(listOf("cafe", "bar"), jobs.map { it.entry.id })
        assertEquals(0.9, jobs.first().share, 1e-9)
    }

    @Test
    fun `a job whose profile was deleted keeps the name its shifts remember`() {
        val facts = listOf(
            fact("a", "2026-03-02", minutes = 600, profileId = "old", profileName = "Old place"),
            fact("b", "2026-03-03", minutes = 400, profileId = "studio", profileName = "Studio"),
        )

        val jobs = OrbitMetrics.jobs(facts, listOf(studio))

        assertEquals(listOf("Old place", "Studio"), jobs.map { it.entry.name })
    }

    @Test
    fun `the legacy single-job set-up has no name of its own`() {
        val facts = listOf(
            fact("a", "2026-03-02", minutes = 600, profileId = null, profileName = null),
            fact("b", "2026-03-03", minutes = 400, profileId = "studio"),
        )

        val legacy = OrbitMetrics.jobs(facts, listOf(studio)).first().entry

        assertNull(legacy.id)
        assertNull("the UI names it with its usual fallback", legacy.name)
    }
}
