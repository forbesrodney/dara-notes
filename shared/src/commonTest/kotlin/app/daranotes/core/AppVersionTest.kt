package app.daranotes.core

import kotlin.test.Test
import kotlin.test.assertEquals

class AppVersionTest {
    @Test fun aBuildNumberCarriesItsDate() {
        assertEquals("Build 29931503 (2026-11-28 18:23 UTC)", AppVersion("1.0.0", 29931503).buildLine)
        assertEquals("Build 29920211 (2026-11-20 22:11 UTC)", AppVersion("1.0.0", 29920211).buildLine)
    }

    @Test fun localBuildsAreDevelopmentBuilds() {
        assertEquals("Development build", AppVersion("1.0.0", 1).buildLine)
        assertEquals("Development build", AppVersion("1.0.0", null).buildLine)
    }
}
