package com.rdf112.sweep.domain.storage

import java.util.Locale

/** Storage totals from StorageStatsManager. dataBytes already includes cacheBytes. */
data class AppStorageFootprint(
    val packageName: String,
    val displayName: String,
    val appBytes: Long,
    val dataBytes: Long,
    val cacheBytes: Long,
) {
    val totalBytes: Long
        get() = saturatedAdd(appBytes.coerceAtLeast(0L), dataBytes.coerceAtLeast(0L))

    val nonCacheDataBytes: Long
        get() = (dataBytes.coerceAtLeast(0L) - cacheBytes.coerceAtLeast(0L)).coerceAtLeast(0L)
}

object AppStorageRadarPolicy {
    fun largestFirst(apps: Iterable<AppStorageFootprint>): List<AppStorageFootprint> =
        apps.sortedWith(
            compareByDescending<AppStorageFootprint> { it.totalBytes }
                .thenBy { it.displayName.lowercase(Locale.ROOT) }
                .thenBy { it.packageName },
        )

    fun bytesFreed(before: AppStorageFootprint, after: AppStorageFootprint): Long =
        (before.totalBytes - after.totalBytes).coerceAtLeast(0L)

    private fun saturatedAdd(left: Long, right: Long): Long =
        if (Long.MAX_VALUE - left < right) Long.MAX_VALUE else left + right
}
