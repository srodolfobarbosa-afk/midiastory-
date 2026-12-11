package com.rdf112.sweep.domain.storage

import kotlin.test.Test
import kotlin.test.assertEquals

class AppStorageRadarPolicyTest {
    @Test
    fun sortsByTotalAppAndDataBytesWithoutCountingCacheTwice() {
        val smaller = footprint("small", app = 200L, data = 300L, cache = 100L)
        val larger = footprint("large", app = 100L, data = 1_900L, cache = 800L)

        assertEquals(listOf("large", "small"), AppStorageRadarPolicy.largestFirst(listOf(smaller, larger)).map { it.packageName })
        assertEquals(2_000L, larger.totalBytes)
        assertEquals(1_100L, larger.nonCacheDataBytes)
    }

    @Test
    fun calculatesNonNegativeBeforeAndAfterSpaceFreed() {
        val before = footprint("app", app = 100L, data = 900L, cache = 400L)
        val after = footprint("app", app = 100L, data = 600L, cache = 100L)

        assertEquals(300L, AppStorageRadarPolicy.bytesFreed(before, after))
        assertEquals(0L, AppStorageRadarPolicy.bytesFreed(after, before))
    }

    private fun footprint(packageName: String, app: Long, data: Long, cache: Long) =
        AppStorageFootprint(packageName, packageName, app, data, cache)
}
