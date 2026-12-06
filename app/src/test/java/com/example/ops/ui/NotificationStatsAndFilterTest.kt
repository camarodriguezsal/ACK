package com.example.ops.ui

import com.example.ops.data.NotificationEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class NotificationStatsAndFilterTest {

    private val now = 1_760_000_000_000L
    private val oneHour = 3_600_000L
    private val oneDay = 86_400_000L

    private val sampleEntities = listOf(
        NotificationEntity(
            id = 1,
            title = "P1: Checkout API",
            body = "500 Internal Server Error",
            packageName = "com.ifountain.opsgenie",
            timestamp = now - oneHour,
            ackTriggered = true,
            isRead = false,
            isStarred = true,
            note = "Escalated \"to\" SRE",
            source = "OpsGenie"
        ),
        NotificationEntity(
            id = 2,
            title = "P2: Auth Service",
            body = "Latency spike",
            packageName = "com.ifountain.opsgenie",
            timestamp = now - 2 * oneDay,
            ackTriggered = false,
            isRead = true,
            isStarred = false,
            note = "",
            source = "OpsGenie"
        ),
        NotificationEntity(
            id = 3,
            title = "Jira: OPS-123",
            body = "Incident review",
            packageName = "com.atlassian.android.jira.core",
            timestamp = now - 10 * oneDay,
            ackTriggered = true,
            isRead = true,
            isStarred = false,
            note = "",
            source = "Jira"
        )
    )

    @Test
    fun `filterNotifications filters by query priority read state and date range`() {
        val byQuery = filterNotifications(
            sampleEntities,
            FilterState(searchQuery = "latency"),
            nowMillis = now
        )
        assertEquals(listOf(2L), byQuery.map { it.id })

        val byPriority = filterNotifications(
            sampleEntities,
            FilterState(selectedPriority = "P1"),
            nowMillis = now
        )
        assertEquals(listOf(1L), byPriority.map { it.id })

        val byUnread = filterNotifications(
            sampleEntities,
            FilterState(readFilter = ReadFilter.UNREAD),
            nowMillis = now
        )
        assertEquals(listOf(1L), byUnread.map { it.id })

        val byStarred = filterNotifications(
            sampleEntities,
            FilterState(readFilter = ReadFilter.STARRED),
            nowMillis = now
        )
        assertEquals(listOf(1L), byStarred.map { it.id })

        val byWeek = filterNotifications(
            sampleEntities,
            FilterState(dateRangeFilter = DateRangeFilter.WEEK),
            nowMillis = now
        )
        assertEquals(listOf(1L, 2L), byWeek.map { it.id })
    }

    @Test
    fun `computeAlertStats returns null for empty list and accurate aggregates otherwise`() {
        assertNull(computeAlertStats(emptyList(), nowMillis = now))

        val stats = computeAlertStats(sampleEntities, nowMillis = now)
        assertNotNull(stats)
        requireNotNull(stats)

        assertEquals(3, stats.total)
        assertEquals(2, stats.ackedCount)
        assertEquals(2f / 3f, stats.ackedRate, 0.001f)
        assertEquals(2, stats.readCount)
        assertEquals(1, stats.unreadCount)
        assertEquals(2, stats.thisWeekCount)
        assertEquals(1, stats.lastWeekCount)
        assertEquals(1, stats.byPriority["P1"])
        assertEquals(1, stats.byPriority["P2"])
        assertEquals(1, stats.byPriority["Otro"])
        assertNotNull(stats.avgTimeBetweenAlertsMinutes)
    }

    @Test
    fun `buildCsvContent formats header and escapes quotes properly`() {
        val csv = buildCsvContent(listOf(sampleEntities.first()), zoneId = ZoneOffset.UTC)
        val lines = csv.trim().lines()
        assertEquals(2, lines.size)
        assertEquals("Fecha,Titulo,Descripcion,ACK,Leida,Destacada,Nota", lines[0])
        assertTrue(lines[1].contains("\"P1: Checkout API\""))
        assertTrue(lines[1].contains("\"Escalated \"\"to\"\" SRE\""))
        assertTrue(lines[1].contains(",Si,No,Si,"))
    }
}
