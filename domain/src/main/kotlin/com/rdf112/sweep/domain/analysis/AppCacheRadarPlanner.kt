package com.rdf112.sweep.domain.analysis

data class AppStorageFootprint(
    val packageName: String,
    val displayName: String,
    val appBytes: Long,
    val dataBytes: Long,
    val cacheBytes: Long,
) {
    /** Android StorageStats.dataBytes already includes cacheBytes. */
    val userDataBytes: Long
        get() = (dataBytes.coerceAtLeast(0L) - cacheBytes.coerceAtLeast(0L)).coerceAtLeast(0L)

    val totalBytes: Long
        get() = appBytes.coerceAtLeast(0L) + dataBytes.coerceAtLeast(0L)
}

object AppCacheRadarPlanner {
    const val DEFAULT_MIN_TOTAL_BYTES: Long = 10L * 1024L * 1024L // 10 MB
    const val DEFAULT_MAX_RESULTS: Int = 40
    const val MIN_VIRAL_SHARE_BYTES: Long = 200L * 1024L * 1024L // 200 MB

    private val sensitivePackageHints = listOf(
        "whatsapp",
        "telegram",
        "signal",
        "chrome",
        "firefox",
        "emmx",
        "opera",
        "brave",
        "authenticator",
        "nubank",
        "itau",
        "bradesco",
        "santander",
        "inter",
        "caixa",
        "bb.android",
        "mercadopago",
        "picpay",
        "paypal",
        "wallet",
        "bank",
    )

    fun rankHeavyApps(
        apps: List<AppStorageFootprint>,
        minTotalBytes: Long = DEFAULT_MIN_TOTAL_BYTES,
        maxResults: Int = DEFAULT_MAX_RESULTS,
    ): List<AppStorageFootprint> {
        val safeMin = minTotalBytes.coerceAtLeast(0L)
        val safeMax = maxResults.coerceAtLeast(1)
        return apps
            .asSequence()
            .filter { it.totalBytes >= safeMin }
            .sortedWith(
                compareByDescending<AppStorageFootprint> { it.totalBytes }
                    .thenByDescending { it.cacheBytes }
                    .thenBy { it.displayName.lowercase() },
            )
            .take(safeMax)
            .toList()
    }

    fun computeFreedBytes(before: AppStorageFootprint, after: AppStorageFootprint): Long {
        return (before.totalBytes - after.totalBytes).coerceAtLeast(0L)
    }

    fun computeFreedCacheBytes(before: AppStorageFootprint, after: AppStorageFootprint): Long {
        return (before.cacheBytes - after.cacheBytes).coerceAtLeast(0L)
    }

    fun totalSafeCacheBytes(apps: List<AppStorageFootprint>): Long {
        return apps.sumOf { it.cacheBytes.coerceAtLeast(0L) }
    }

    fun isSensitiveAppPackage(packageName: String): Boolean {
        val lower = packageName.lowercase()
        return sensitivePackageHints.any { hint -> lower.contains(hint) }
    }

    fun shouldOfferPostCleanShare(freedBytes: Long): Boolean {
        return freedBytes >= MIN_VIRAL_SHARE_BYTES
    }
}
