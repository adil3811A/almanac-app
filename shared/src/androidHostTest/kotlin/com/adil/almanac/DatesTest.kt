package com.adil.almanac

import com.adil.almanac.ui.dayAndMonth
import com.adil.almanac.ui.timeAgo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class DatesTest {
    @Test
    fun dates() {
        assertEquals("25 December", dayAndMonth("2026-12-25"))
        assertEquals("1 January", dayAndMonth("2027-01-01"))
        assertEquals("soon", dayAndMonth("soon"))
    }

    @Test
    fun ages() {
        val now = Instant.parse("2026-12-26T12:00:00Z")
        assertEquals("now", timeAgo("2026-12-26T12:05:00Z", now))
        assertEquals("30m ago", timeAgo("2026-12-26T11:30:00Z", now))
        assertEquals("23h ago", timeAgo("2026-12-25T12:30:00Z", now))
        assertEquals("1d ago", timeAgo("2026-12-25T12:00:00Z", now))
        assertEquals("", timeAgo("", now))
    }
}
