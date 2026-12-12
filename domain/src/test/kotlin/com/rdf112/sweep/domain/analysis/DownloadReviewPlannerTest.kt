package com.rdf112.sweep.domain.analysis

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadReviewPlannerTest {
    @Test fun onlyOldApkFilesEnterInstallerGroup() {
        val now = 2_000_000_000L
        assertEquals(setOf(DownloadReviewGroup.OLD_INSTALLER_APK),
            DownloadReviewPlanner.classify("setup.APK", 1_000L, now - DownloadReviewPlanner.OLD_APK_AGE_SECONDS, now))
        assertEquals(emptySet<DownloadReviewGroup>(),
            DownloadReviewPlanner.classify("new.apk", 1_000L, now - 1L, now))
    }

    @Test fun zipThresholdIsStrictlyAboveTwentyMiB() {
        val threshold = DownloadReviewPlanner.LARGE_ZIP_BYTES
        assertEquals(emptySet<DownloadReviewGroup>(), DownloadReviewPlanner.classify("archive.zip", threshold, 1L, 2L))
        assertEquals(setOf(DownloadReviewGroup.LARGE_ZIP),
            DownloadReviewPlanner.classify("archive.ZIP", threshold + 1, 1L, 2L))
    }
}
