package com.bharath.focusguard.util

import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Detects whether Instagram (`com.instagram.android`) is currently playing a Reel
 * and whether the user has moved to a *new* Reel (ignoring comment sheets, like taps,
 * and tiny scroll jitter).
 *
 * Pure state-transition helpers are separated from [AccessibilityNodeInfo] traversal
 * so all edge cases are covered by JVM unit tests.
 */
object InstagramReelDetector {
    const val INSTAGRAM_PACKAGE = "com.instagram.android"
    const val MAX_GRACE_MILLIS = 90_000L

    private val REEL_ROOT_IDS = listOf(
        "com.instagram.android:id/root_clips_layout",
        "com.instagram.android:id/clips_viewer_view_pager",
        "com.instagram.android:id/clips_video_container",
    )

    private val REEL_SIGNATURE_IDS = listOf(
        "com.instagram.android:id/clips_author_username",
        "com.instagram.android:id/clips_caption_component",
        "com.instagram.android:id/clips_audio_attribution_title",
        "com.instagram.android:id/clips_author_info_container",
    )

    private val COMMENT_SHEET_IDS = listOf(
        "com.instagram.android:id/layout_comment_thread_edittext",
        "com.instagram.android:id/comment_composer_edittext",
        "com.instagram.android:id/row_comment_textview_comment",
    )

    data class ReelSnapshot(
        val inReelsPlayer: Boolean,
        val commentsSheetOpen: Boolean = false,
        val pagerIndex: Int? = null,
        val reelSignature: String? = null,
    )

    data class PendingReelClose(
        val packageName: String,
        val startedAtMillis: Long,
        val deadlineMillis: Long,
        val initialPagerIndex: Int?,
        val initialSignature: String?,
    )

    enum class ReelDecision {
        WAIT,
        CLOSE_NEW_REEL,
        CLOSE_LEFT_REELS,
        CLOSE_TIMEOUT,
    }

    /**
     * Pure transition evaluator for an active Reels grace-close window.
     */
    fun evaluateTransition(
        pending: PendingReelClose,
        snapshot: ReelSnapshot,
        nowMillis: Long,
    ): ReelDecision {
        if (nowMillis >= pending.deadlineMillis) return ReelDecision.CLOSE_TIMEOUT
        if (!snapshot.inReelsPlayer) return ReelDecision.CLOSE_LEFT_REELS
        if (snapshot.commentsSheetOpen) return ReelDecision.WAIT

        if (pending.initialPagerIndex != null &&
            snapshot.pagerIndex != null &&
            snapshot.pagerIndex != pending.initialPagerIndex
        ) {
            return ReelDecision.CLOSE_NEW_REEL
        }

        if (pending.initialSignature != null &&
            snapshot.reelSignature != null &&
            snapshot.reelSignature != pending.initialSignature
        ) {
            return ReelDecision.CLOSE_NEW_REEL
        }

        return ReelDecision.WAIT
    }

    /**
     * Fills in baseline pager/signature fields if they were null when the grace window started,
     * preventing a false close on the very first populated frame.
     */
    fun backfillBaseline(
        pending: PendingReelClose,
        snapshot: ReelSnapshot,
    ): PendingReelClose {
        val nextIndex = pending.initialPagerIndex ?: snapshot.pagerIndex
        val nextSig = pending.initialSignature ?: snapshot.reelSignature
        return if (nextIndex == pending.initialPagerIndex && nextSig == pending.initialSignature) {
            pending
        } else {
            pending.copy(initialPagerIndex = nextIndex, initialSignature = nextSig)
        }
    }

    /**
     * Inspects the active Instagram window hierarchy and optional scroll event.
     * Never stores or logs raw text; only hashes identifying Reel metadata locally.
     */
    fun inspectActiveWindow(
        root: AccessibilityNodeInfo?,
        event: AccessibilityEvent?,
    ): ReelSnapshot {
        if (root == null) return ReelSnapshot(inReelsPlayer = false)
        val pkg = root.packageName?.toString()
        if (pkg != INSTAGRAM_PACKAGE) return ReelSnapshot(inReelsPlayer = false)

        val inReels = hasAnyViewId(root, REEL_ROOT_IDS) || hasAnyViewId(root, REEL_SIGNATURE_IDS)
        if (!inReels) {
            return ReelSnapshot(inReelsPlayer = false)
        }

        val commentsOpen = hasAnyViewId(root, COMMENT_SHEET_IDS)
        val pagerIndex = if (!commentsOpen) extractPagerIndex(event) else null
        val sig = extractHashedSignature(root)

        return ReelSnapshot(
            inReelsPlayer = true,
            commentsSheetOpen = commentsOpen,
            pagerIndex = pagerIndex,
            reelSignature = sig,
        )
    }

    private fun extractPagerIndex(event: AccessibilityEvent?): Int? {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED) return null
        val src = event.source
        val viewId = try { src?.viewIdResourceName } catch (_: Exception) { null }
        safeRecycle(src)

        // Ignore comment list or horizontal carousel scrolls; accept the Reels vertical pager
        if (viewId != null && viewId.contains("comment", ignoreCase = true)) return null
        val isClipsPager = viewId == "com.instagram.android:id/clips_viewer_view_pager" ||
            (event.className?.toString()?.contains("ViewPager", ignoreCase = true) == true)
        if (!isClipsPager) return null

        val idx = event.fromIndex
        return if (idx >= 0) idx else null
    }

    private fun extractHashedSignature(root: AccessibilityNodeInfo): String? {
        val parts = mutableListOf<String>()
        for (id in REEL_SIGNATURE_IDS) {
            val nodes = try {
                root.findAccessibilityNodeInfosByViewId(id)
            } catch (_: Exception) {
                emptyList()
            }
            for (n in nodes) {
                val txt = n.text?.toString()?.trim()
                val desc = n.contentDescription?.toString()?.trim()
                if (!txt.isNullOrEmpty()) parts.add("$id:$txt")
                else if (!desc.isNullOrEmpty()) parts.add("$id:$desc")
                safeRecycle(n)
            }
        }
        if (parts.isEmpty()) return null
        // Store only a non-reversible integer hash so zero screen text is retained
        return parts.joinToString("|").hashCode().toString()
    }

    private fun hasAnyViewId(root: AccessibilityNodeInfo, ids: List<String>): Boolean {
        for (id in ids) {
            val nodes = try {
                root.findAccessibilityNodeInfosByViewId(id)
            } catch (_: Exception) {
                emptyList()
            }
            val found = nodes.isNotEmpty()
            for (n in nodes) safeRecycle(n)
            if (found) return true
        }
        return false
    }

    @Suppress("DEPRECATION")
    private fun safeRecycle(node: AccessibilityNodeInfo?) {
        if (node == null) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            try {
                node.recycle()
            } catch (_: Exception) {
            }
        }
    }
}
