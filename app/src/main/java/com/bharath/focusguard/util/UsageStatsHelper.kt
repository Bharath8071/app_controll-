package com.bharath.focusguard.util

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object UsageStatsHelper {
    /** Per-day, per-package real usage used by the analytics chart. */
    data class DayUsage(
        val epochDay: Long,
        val packageName: String,
        val minutes: Int
    )

    /** Minutes in monitored packages per day for the last 7 days (phone-wide real usage). */
    fun queryLast7Days(context: Context, packages: Set<String>): List<Pair<String, Long>> {
        if (packages.isEmpty() || !PermissionUtils.hasUsageAccess(context)) return emptyList()
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyList()
            val end = System.currentTimeMillis()
            // BUG: this used to be 7 * 24 * 60_000 (2.8 hours), so almost all
            // weekly usage was dropped from the card.
            val start = end - TimeUnit.DAYS.toMillis(7)
            // Aggregate over the exact range; queryUsageStats(INTERVAL_DAILY)
            // returns whole daily buckets, including minutes outside the range.
            val stats = usm.queryAndAggregateUsageStats(start, end) ?: return emptyList()
            bucketize(stats.values.map { it.packageName to it.totalTimeInForeground }, packages)
        } catch (_: Exception) { emptyList() }
    }

    /**
     * Queries the last 7 local calendar days (midnight-to-midnight, and up to now
     * for today) using exact UsageEvents (foreground/background/screen-off),
     * matching Android Digital Wellbeing instead of overlapping UsageStats buckets.
     * Excludes system/background apps and FocusGuard itself.
     */
    fun queryLast7DaysPerDay(context: Context, packages: Set<String> = emptySet()): List<DayUsage> {
        if (!PermissionUtils.hasUsageAccess(context)) return emptyList()
        val totals = queryEventsPerDayMillis(context, daysCount = 7)
        return totals.mapNotNull { (key, millis) ->
            val mins = (millis / 60_000L).toInt()
            if (mins > 0) DayUsage(key.first, key.second, mins) else null
        }
    }

    /**
     * Exact event-based foreground millis per `(epochDay, packageName)` over the
     * last [daysCount] local calendar days, sliced cleanly at local midnight and
     * closed on background, screen-off (16), keyguard (17), or shutdown (26).
     */
    private fun queryEventsPerDayMillis(
        context: Context,
        daysCount: Int,
    ): Map<Pair<Long, String>, Long> {
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyMap()
            val pm = context.packageManager
            val selfPkg = context.packageName
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val firstDay = today.minusDays((daysCount - 1).coerceAtLeast(0).toLong())
            val firstDayStart = firstDay.atStartOfDay(zone).toInstant().toEpochMilli()
            val now = System.currentTimeMillis()
            if (now <= firstDayStart) return emptyMap()

            // Look back 6h before firstDayStart so sessions already open at midnight are captured.
            val lookbackStart = firstDayStart - TimeUnit.HOURS.toMillis(6)
            val events = usm.queryEvents(lookbackStart, now) ?: return emptyMap()

            val userAppCache = mutableMapOf<String, Boolean>()
            val totals = mutableMapOf<Pair<Long, String>, Long>()

            fun recordInterval(pkg: String, rawStart: Long, rawEnd: Long) {
                val start = maxOf(rawStart, firstDayStart)
                val end = minOf(rawEnd, now)
                if (end <= start) return
                val include = userAppCache.getOrPut(pkg) { isUserFacingApp(pm, pkg, selfPkg) }
                if (!include) return

                var day = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
                val endDay = Instant.ofEpochMilli(end - 1L).atZone(zone).toLocalDate()
                while (!day.isAfter(endDay)) {
                    val dayStart = day.atStartOfDay(zone).toInstant().toEpochMilli()
                    val dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                    val segStart = maxOf(start, dayStart)
                    val segEnd = minOf(end, dayEnd)
                    if (segEnd > segStart) {
                        val key = day.toEpochDay() to pkg
                        totals[key] = (totals[key] ?: 0L) + (segEnd - segStart)
                    }
                    day = day.plusDays(1)
                }
            }

            val openClasses = mutableMapOf<String, MutableSet<String>>()
            val pkgStart = mutableMapOf<String, Long>()
            val ev = UsageEvents.Event()

            @Suppress("DEPRECATION")
            val fgEvent = UsageEvents.Event.MOVE_TO_FOREGROUND
            @Suppress("DEPRECATION")
            val bgEvent = UsageEvents.Event.MOVE_TO_BACKGROUND

            fun closePkg(pkg: String, t: Long) {
                openClasses.remove(pkg)
                val start = pkgStart.remove(pkg) ?: return
                recordInterval(pkg, start, t)
            }

            fun closeAll(t: Long) {
                val open = pkgStart.keys.toList()
                for (p in open) closePkg(p, t)
                openClasses.clear()
            }

            fun isTransientSystemOverlay(pkg: String): Boolean =
                pkg == "com.android.systemui" ||
                    pkg == "com.android.permissioncontroller" ||
                    pkg == "com.google.android.permissioncontroller"

            while (events.hasNextEvent()) {
                events.getNextEvent(ev)
                val t = ev.timeStamp
                val pkg = ev.packageName ?: continue
                val cls = ev.className ?: ""
                when (ev.eventType) {
                    fgEvent -> {
                        if (isTransientSystemOverlay(pkg)) continue
                        val others = pkgStart.keys.filter { it != pkg }
                        for (other in others) closePkg(other, t)
                        openClasses.getOrPut(pkg) { mutableSetOf() }.add(cls)
                        pkgStart.putIfAbsent(pkg, t)
                    }
                    bgEvent -> {
                        val classes = openClasses[pkg]
                        if (classes != null) {
                            classes.remove(cls)
                            if (classes.isEmpty()) {
                                closePkg(pkg, t)
                            }
                        }
                    }
                    16, // SCREEN_NON_INTERACTIVE
                    17, // KEYGUARD_SHOWN
                    26  // DEVICE_SHUTDOWN
                    -> closeAll(t)
                }
            }

            closeAll(now)

            totals
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun isUserFacingApp(pm: PackageManager, pkg: String, selfPkg: String): Boolean {
        if (pkg == selfPkg || pkg == "com.android.settings") return false
        return try {
            if (pm.getLaunchIntentForPackage(pkg) == null) return false
            val info = pm.getApplicationInfo(pkg, 0)
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isUpdatedSystem = (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            !isSystem || isUpdatedSystem
        } catch (_: Exception) {
            false
        }
    }

    /** One slice in the Home "Total time on phone" pie chart. */
    data class PieSlice(
        val label: String,
        val millis: Long,
        val isOther: Boolean = false
    )

    /**
     * Real phone-wide usage across user-facing apps for today (midnight to now).
     * Uses the same exact UsageEvents calculation as Analytics so Home & Stats match.
     * Returns an empty list if Usage Access permission is not granted.
     */
    fun queryTodayAllApps(context: Context): List<Pair<String, Long>> {
        if (!PermissionUtils.hasUsageAccess(context)) return emptyList()
        val totals = queryEventsPerDayMillis(context, daysCount = 1)
        return totals
            .filter { it.value >= 60_000L }
            .map { (key, millis) -> key.second to millis }
            .sortedByDescending { it.second }
    }

    /**
     * Pure: converts `(packageName, millis)` pairs into at most 4 pie slices:
     * the top 3 apps individually plus a summed "Other" slice when more exist.
     */
    fun topThreePlusOther(
        rows: List<Pair<String, Long>>,
        labelFor: (String) -> String
    ): List<PieSlice> {
        val positive = rows.filter { it.second > 0L }.sortedByDescending { it.second }
        if (positive.isEmpty()) return emptyList()
        val top = positive.take(3).map { (pkg, ms) ->
            PieSlice(label = labelFor(pkg), millis = ms, isOther = false)
        }
        val restMs = positive.drop(3).sumOf { it.second }
        return if (restMs > 0L) {
            top + PieSlice(label = "Other", millis = restMs, isOther = true)
        } else {
            top
        }
    }

    /** Pure: sum foreground millis per package for testability. */
    fun bucketize(rows: List<Pair<String, Long>>, packages: Set<String>): List<Pair<String, Long>> {
        val map = mutableMapOf<String, Long>()
        for ((pkg, ms) in rows) {
            if (pkg in packages) map[pkg] = (map[pkg] ?: 0L) + ms
        }
        return map.toList().sortedByDescending { it.second }
    }
}
