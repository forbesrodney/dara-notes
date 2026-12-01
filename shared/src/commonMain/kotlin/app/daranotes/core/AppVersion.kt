@file:OptIn(ExperimentalTime::class)

package app.daranotes.core

import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * The app's version ("1.0.0") and build number, as the About box shows them. Release builds
 * are numbered by the minutes since 1970-01-01 UTC at their commit (scripts/build-number.sh),
 * so the number carries its own date; scripts/build-commit.sh turns it back into the commit.
 */
data class AppVersion(val name: String, val build: Long?) {
    /** Whether [build] is a real build number, not the 1 of a build made in Xcode or Android Studio. */
    val numbered: Boolean get() = build != null && build >= MIN_BUILD

    /** "Build 29931503 (2026-11-28 18:23 UTC)", or "Development build". */
    val buildLine: String
        get() {
            if (!numbered) return "Development build"
            val t = Instant.fromEpochSeconds(build!! * 60).toLocalDateTime(TimeZone.UTC)
            val date = "${t.year}-${Dates.pad(t.month.number)}-${Dates.pad(t.day)}"
            return "Build $build ($date ${Dates.pad(t.hour)}:${Dates.pad(t.minute)} UTC)"
        }

    companion object {
        /** 1989 in minutes since 1970: anything lower isn't a commit-time build number. */
        private const val MIN_BUILD = 10_000_000L
    }
}
