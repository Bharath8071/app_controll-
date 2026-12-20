package com.bharath.focusguard.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageStatsHelperTest {

    private fun simpleLabel(pkg: String): String = when (pkg) {
        "com.instagram.android" -> "Instagram"
        "com.google.android.youtube" -> "YouTube"
        "com.twitter.android" -> "X"
        "com.reddit.frontpage" -> "Reddit"
        "com.whatsapp" -> "WhatsApp"
        else -> pkg
    }

    @Test
    fun topThreePlusOther_emptyList() {
        assertTrue(UsageStatsHelper.topThreePlusOther(emptyList(), ::simpleLabel).isEmpty())
    }

    @Test
    fun topThreePlusOther_filtersZeroValues() {
        val rows = listOf("com.whatsapp" to 0L, "com.instagram.android" to -5L)
        assertTrue(UsageStatsHelper.topThreePlusOther(rows, ::simpleLabel).isEmpty())
    }

    @Test
    fun topThreePlusOther_threeOrFewerNoOtherSlice() {
        val rows = listOf(
            "com.twitter.android" to 60_000L,
            "com.instagram.android" to 180_000L,
            "com.google.android.youtube" to 120_000L,
        )
        val slices = UsageStatsHelper.topThreePlusOther(rows, ::simpleLabel)
        assertEquals(3, slices.size)
        assertEquals("Instagram", slices[0].label)
        assertEquals("YouTube", slices[1].label)
        assertEquals("X", slices[2].label)
        assertFalse(slices.any { it.isOther })
    }

    @Test
    fun topThreePlusOther_groupsRemainingIntoOther() {
        val rows = listOf(
            "com.instagram.android" to 600_000L,
            "com.google.android.youtube" to 400_000L,
            "com.twitter.android" to 200_000L,
            "com.reddit.frontpage" to 100_000L,
            "com.whatsapp" to 50_000L,
        )
        val slices = UsageStatsHelper.topThreePlusOther(rows, ::simpleLabel)
        assertEquals(4, slices.size)
        assertEquals("Instagram", slices[0].label)
        assertEquals("YouTube", slices[1].label)
        assertEquals("X", slices[2].label)
        assertEquals("Other", slices[3].label)
        assertEquals(150_000L, slices[3].millis)
        assertTrue(slices[3].isOther)
    }
}
