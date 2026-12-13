package com.rdf112.sweep.domain.analysis

enum class DownloadReviewGroup { OLD_INSTALLER_APK, LARGE_ZIP }

/** Pure classification only: download files remain proposals for user review. */
object DownloadReviewPlanner {
    const val OLD_APK_AGE_SECONDS = 90L * 24L * 60L * 60L
    const val LARGE_ZIP_BYTES = 20L * 1024L * 1024L

    fun classify(displayName: String, sizeBytes: Long, dateModifiedSeconds: Long, nowSeconds: Long): Set<DownloadReviewGroup> {
        val name = displayName.lowercase()
        return buildSet {
            if (name.endsWith(".apk") && dateModifiedSeconds > 0L &&
                dateModifiedSeconds <= nowSeconds - OLD_APK_AGE_SECONDS
            ) add(DownloadReviewGroup.OLD_INSTALLER_APK)
            if (name.endsWith(".zip") && sizeBytes > LARGE_ZIP_BYTES) add(DownloadReviewGroup.LARGE_ZIP)
        }
    }
}
