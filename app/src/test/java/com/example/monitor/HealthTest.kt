package com.example.monitor

import com.example.ui.v2.agoText
import org.junit.Assert.assertEquals
import org.junit.Test

class HealthTest {
    private val now = 1_000_000_000L

    @Test fun `no internet is red, whatever else`() {
        assertEquals(Health.RED, Health.of(network = false, lastOkAt = now, lastFailed = false, syncOk = true, unsent = 0, now = now))
    }

    @Test fun `never reached the server is red`() {
        assertEquals(Health.RED, Health.of(true, 0L, false, true, 0, now))
    }

    @Test fun `a recent answer with current data is green`() {
        assertEquals(Health.GREEN, Health.of(true, now - 10_000, false, true, 0, now))
    }

    @Test fun `a failed ping keeps green only while the last answer is recent`() {
        assertEquals(Health.GREEN, Health.of(true, now - 20_000, true, true, 0, now))
        assertEquals(Health.RED, Health.of(true, now - Health.STALE_MS - 1, true, true, 0, now))
    }

    @Test fun `no answer for long is red even without a failure`() {
        assertEquals(Health.RED, Health.of(true, now - Health.STALE_MS * 2 - 1, false, true, 0, now))
    }

    @Test fun `server answers but a sync failed or edits wait is amber`() {
        assertEquals(Health.AMBER, Health.of(true, now - 5_000, false, false, 0, now))
        assertEquals(Health.AMBER, Health.of(true, now - 5_000, false, true, 3, now))
    }

    @Test fun `ago text`() {
        val t = java.time.Instant.parse("2026-12-10T12:00:00Z").toEpochMilli()
        assertEquals("لم يظهر بعد", agoText(null, t))
        assertEquals("الآن", agoText("2026-12-10T11:59:30Z", t))
        assertEquals("من 10 دقيقة", agoText("2026-12-10T11:50:00Z", t))
        assertEquals("من ساعتين", agoText("2026-12-10T10:00:00Z", t))
        assertEquals("من يومين", agoText("2026-12-08T12:00:00Z", t))
    }
}
