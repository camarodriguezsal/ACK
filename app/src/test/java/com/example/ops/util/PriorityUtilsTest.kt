package com.example.ops.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PriorityUtilsTest {

    @Test
    fun `priorityFromTitle extracts P1 through P5 case-insensitively`() {
        assertEquals("P1", priorityFromTitle("P1: Payments API down"))
        assertEquals("P2", priorityFromTitle("p2 - High latency"))
        assertEquals("P3", priorityFromTitle("P3 Disk usage 85%"))
        assertEquals("P4", priorityFromTitle("P4: Minor warning"))
        assertEquals("P5", priorityFromTitle("p5 info"))
    }

    @Test
    fun `priorityFromTitle returns null when no priority prefix`() {
        assertNull(priorityFromTitle("Jira: Ticket assigned"))
        assertNull(priorityFromTitle("P6: Invalid priority"))
        assertNull(priorityFromTitle(""))
    }

    @Test
    fun `serviceNameFromTitle strips priority prefix and truncates to 30 chars`() {
        assertEquals("Payments API", serviceNameFromTitle("P1: Payments API"))
        assertEquals("Auth Service", serviceNameFromTitle("p2 - Auth Service"))
        assertEquals("Plain Alert Title", serviceNameFromTitle("Plain Alert Title"))

        val longName = "P1: " + "A".repeat(50)
        assertEquals(30, serviceNameFromTitle(longName).length)
    }
}
