package com.example.monitor

import com.example.data.remote.OnlineApi
import com.example.ui.v2.AppVersionState
import com.example.ui.v2.appVersionState
import com.example.ui.v2.appVersionText
import com.example.ui.v2.compareVersions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTest {
    private fun p(platform: String?, app: String?, android: String? = null) =
        OnlineApi.Presence("u", "2026-12-10T12:00:00Z", platform, app, true, true, null, null, android, null)

    @Test fun `versions compare as numbers`() {
        assertTrue(compareVersions("1.1.10", "1.1.9") > 0)
        assertEquals(0, compareVersions("1.1.47", "1.1.47"))
        assertTrue(compareVersions("1.1.46", "1.1.47") < 0)
    }

    @Test fun `latest, old and never opened`() {
        assertEquals(AppVersionState.LATEST, appVersionState(p("android", "1.1.47"), "1.1.47"))
        assertEquals(AppVersionState.OLD, appVersionState(p("android", "1.1.45"), "1.1.47"))
        assertEquals(AppVersionState.NONE, appVersionState(null, "1.1.47"))
        assertEquals(AppVersionState.NONE, appVersionState(p("web", "web"), "1.1.47"))
        assertNull(appVersionState(p("android", "1.1.45"), null))
    }

    @Test fun `website visit keeps the last app version`() {
        assertEquals(AppVersionState.OLD, appVersionState(p("web", "web", android = "1.1.40"), "1.1.47"))
        assertEquals("التطبيق 1.1.40: نسخة قديمة (الأحدث 1.1.47)", appVersionText(p("web", "web", android = "1.1.40"), "1.1.47"))
        assertEquals("التطبيق 1.1.47 (آخر إصدار ✓)", appVersionText(p("android", "1.1.47"), "1.1.47"))
        assertEquals("ما فتحش التطبيق لسه", appVersionText(null, "1.1.47"))
    }
}
