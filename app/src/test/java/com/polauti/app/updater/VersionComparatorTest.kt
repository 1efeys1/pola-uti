package com.polauti.app.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {

    @Test
    fun comparesSemanticVersionsSafely() {
        assertTrue(VersionComparator.isRemoteNewer("1.0.0", "v1.1.0"))
        assertTrue(VersionComparator.isRemoteNewer("1.0.0", "1.0.1"))
        assertTrue(VersionComparator.isRemoteNewer("1.2.3", "v2.0.0"))
        assertFalse(VersionComparator.isRemoteNewer("1.0.0", "v1.0.0"))
        assertFalse(VersionComparator.isRemoteNewer("1.2.0", "v1.1.9"))
        assertFalse(VersionComparator.isRemoteNewer("1.0.0", "invalid"))
        assertFalse(VersionComparator.isRemoteNewer("1.0.0", ""))
        assertTrue(VersionComparator.isRemoteNewer("1.0.0", "v1.0.1-beta1"))
    }

    @Test
    fun extractsReleaseTagFromGithubRedirectLocation() {
        assertEquals(
            "v1.0.3",
            GithubReleaseChecker.extractTagFromReleaseRedirect(
                "https://github.com/1efeys1/pola-uti/releases/tag/v1.0.3",
            ),
        )
        assertEquals(
            "v1.2.0",
            GithubReleaseChecker.extractTagFromReleaseRedirect(
                "/1efeys1/pola-uti/releases/tag/v1.2.0?foo=1",
            ),
        )
        assertNull(
            GithubReleaseChecker.extractTagFromReleaseRedirect(
                "https://github.com/1efeys1/pola-uti/releases",
            ),
        )
        assertNull(GithubReleaseChecker.extractTagFromReleaseRedirect(null))
        assertNull(GithubReleaseChecker.extractTagFromReleaseRedirect(""))
    }
}
