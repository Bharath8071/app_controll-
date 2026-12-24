package com.bharath.focusguard.util

import org.junit.Assert.assertEquals
import org.junit.Test

class InstagramReelDetectorTest {

    private fun pending(
        started: Long = 1_000L,
        index: Int? = 2,
        sig: String? = "sig_a",
    ) = InstagramReelDetector.PendingReelClose(
        packageName = InstagramReelDetector.INSTAGRAM_PACKAGE,
        startedAtMillis = started,
        deadlineMillis = started + InstagramReelDetector.MAX_GRACE_MILLIS,
        initialPagerIndex = index,
        initialSignature = sig,
    )

    @Test
    fun sameReelKeepsWaiting() {
        val decision = InstagramReelDetector.evaluateTransition(
            pending = pending(),
            snapshot = InstagramReelDetector.ReelSnapshot(
                inReelsPlayer = true,
                commentsSheetOpen = false,
                pagerIndex = 2,
                reelSignature = "sig_a",
            ),
            nowMillis = 15_000L,
        )
        assertEquals(InstagramReelDetector.ReelDecision.WAIT, decision)
    }

    @Test
    fun commentsOpenNeverTriggersFalseClose() {
        val decision = InstagramReelDetector.evaluateTransition(
            pending = pending(),
            snapshot = InstagramReelDetector.ReelSnapshot(
                inReelsPlayer = true,
                commentsSheetOpen = true,
                pagerIndex = 99,
                reelSignature = "sig_comment_scroll",
            ),
            nowMillis = 20_000L,
        )
        assertEquals(InstagramReelDetector.ReelDecision.WAIT, decision)
    }

    @Test
    fun pagerIndexChangeClosesForNewReel() {
        val decision = InstagramReelDetector.evaluateTransition(
            pending = pending(index = 2, sig = "sig_a"),
            snapshot = InstagramReelDetector.ReelSnapshot(
                inReelsPlayer = true,
                commentsSheetOpen = false,
                pagerIndex = 3,
                reelSignature = "sig_a",
            ),
            nowMillis = 22_000L,
        )
        assertEquals(InstagramReelDetector.ReelDecision.CLOSE_NEW_REEL, decision)
    }

    @Test
    fun signatureChangeClosesWhenPagerIndexUnavailable() {
        val decision = InstagramReelDetector.evaluateTransition(
            pending = pending(index = null, sig = "sig_a"),
            snapshot = InstagramReelDetector.ReelSnapshot(
                inReelsPlayer = true,
                commentsSheetOpen = false,
                pagerIndex = null,
                reelSignature = "sig_b",
            ),
            nowMillis = 22_000L,
        )
        assertEquals(InstagramReelDetector.ReelDecision.CLOSE_NEW_REEL, decision)
    }

    @Test
    fun leavingReelsClosesImmediately() {
        val decision = InstagramReelDetector.evaluateTransition(
            pending = pending(),
            snapshot = InstagramReelDetector.ReelSnapshot(inReelsPlayer = false),
            nowMillis = 5_000L,
        )
        assertEquals(InstagramReelDetector.ReelDecision.CLOSE_LEFT_REELS, decision)
    }

    @Test
    fun deadlineReachedTriggersTimeoutClose() {
        val p = pending(started = 1_000L)
        val decision = InstagramReelDetector.evaluateTransition(
            pending = p,
            snapshot = InstagramReelDetector.ReelSnapshot(
                inReelsPlayer = true,
                pagerIndex = 2,
                reelSignature = "sig_a",
            ),
            nowMillis = p.deadlineMillis,
        )
        assertEquals(InstagramReelDetector.ReelDecision.CLOSE_TIMEOUT, decision)
    }

    @Test
    fun backfillBaselinePreventsInstantFalseClose() {
        val initial = pending(index = null, sig = null)
        val firstSnap = InstagramReelDetector.ReelSnapshot(
            inReelsPlayer = true,
            pagerIndex = 4,
            reelSignature = "sig_first",
        )
        val updated = InstagramReelDetector.backfillBaseline(initial, firstSnap)
        assertEquals(4, updated.initialPagerIndex)
        assertEquals("sig_first", updated.initialSignature)
        assertEquals(
            InstagramReelDetector.ReelDecision.WAIT,
            InstagramReelDetector.evaluateTransition(updated, firstSnap, 10_000L),
        )
    }
}
