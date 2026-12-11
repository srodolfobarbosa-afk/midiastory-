package com.rdf112.sweep.domain.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCacheRadarPlannerTest {

    @Test
    fun rankHeavyAppsSortsByTotalDescThenCacheDescAndFiltersSmallApps() {
        val mb = 1024L * 1024L
        val apps = listOf(
            AppStorageFootprint("com.small.app", "Small", 2 * mb, 1 * mb, 1 * mb),
            AppStorageFootprint("com.dola.app", "Dola", 678 * mb, 78 * mb, 23 * mb),
            AppStorageFootprint("com.android.chrome", "Chrome", 257 * mb, 8080 * mb, 1990 * mb),
            AppStorageFootprint("com.claude.app", "Claude", 127 * mb, 8 * mb, 3 * mb),
        )

        val ranked = AppCacheRadarPlanner.rankHeavyApps(apps, minTotalBytes = 10 * mb, maxResults = 10)
        assertEquals(3, ranked.size)
        assertEquals("com.android.chrome", ranked[0].packageName)
        assertEquals("com.dola.app", ranked[1].packageName)
        assertEquals("com.claude.app", ranked[2].packageName)
    }

    @Test
    fun computeFreedBytesAndCacheCalculateDeltaAndNeverReturnNegative() {
        val mb = 1024L * 1024L
        val before = AppStorageFootprint("com.android.chrome", "Chrome", 257 * mb, 8080 * mb, 1990 * mb)
        val after = AppStorageFootprint("com.android.chrome", "Chrome", 257 * mb, 6100 * mb, 10 * mb)

        assertEquals((257 + 8080) * mb, before.totalBytes)
        assertEquals(6090 * mb, before.userDataBytes)
        assertEquals(6090 * mb, after.userDataBytes)
        assertEquals(1980 * mb, AppCacheRadarPlanner.computeFreedBytes(before, after))
        assertEquals(1980 * mb, AppCacheRadarPlanner.computeFreedCacheBytes(before, after))
        assertEquals(0L, AppCacheRadarPlanner.computeFreedBytes(after, before))
    }

    @Test
    fun isSensitiveAppPackageFlagsBrowsersMessengersAndBanks() {
        assertTrue(AppCacheRadarPlanner.isSensitiveAppPackage("com.android.chrome"))
        assertTrue(AppCacheRadarPlanner.isSensitiveAppPackage("com.whatsapp"))
        assertTrue(AppCacheRadarPlanner.isSensitiveAppPackage("com.nu.production.nubank"))
        assertFalse(AppCacheRadarPlanner.isSensitiveAppPackage("com.example.puzzle.game"))
    }
}
