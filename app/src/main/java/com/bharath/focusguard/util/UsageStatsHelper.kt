package com.bharath.focusguard.util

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
     * for today) using exact range aggregation so usage never shifts across
     * Android's INTERVAL_DAILY bucket boundaries.
     * Excludes system/background apps and FocusGuard itself.
     */
    fun queryLast7DaysPerDay(context: Context, packages: Set<String> = emptySet()): List<DayUsage> {
        if (!PermissionUtils.hasUsageAccess(context)) return emptyList()
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyList()
            val pm = context.packageManager
            val selfPkg = context.packageName
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val now = System.currentTimeMillis()
            val userAppCache = mutableMapOf<String, Boolean>()
            val result = mutableListOf<DayUsage>()

            for (offset in 6 downTo 0) {
                val day = today.minusDays(offset.toLong())
                val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
                val end = if (offset == 0) now else day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                if (end <= start) continue

                val stats = usm.queryAndAggregateUsageStats(start, end) ?: continue
                val epochDay = day.toEpochDay()
                val byPkg = mutableMapOf<String, Long>()
                for (s in stats.values) {
                    val pkg = s.packageName
                    if (s.totalTimeInForeground < 60_000L) continue
                    val include = userAppCache.getOrPut(pkg) { isUserFacingApp(pm, pkg, selfPkg) }
                    if (!include) continue
                    byPkg[pkg] = (byPkg[pkg] ?: 0L) + s.totalTimeInForeground
                }
                for ((pkg, millis) in byPkg) {
                    val mins = (millis / 60_000L).toInt()
                    if (mins > 0) result += DayUsage(epochDay, pkg, mins)
                }
            }
            result
        } catch (_: Exception) { emptyList() }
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
     * Returns an empty list if Usage Access permission is not granted.
     */
    fun queryTodayAllApps(context: Context): List<Pair<String, Long>> {
        if (!PermissionUtils.hasUsageAccess(context)) return emptyList()
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyList()
            val zone = ZoneId.systemDefault()
            val start = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
            val end = System.currentTimeMillis()
            if (end <= start) return emptyList()
            val stats = usm.queryAndAggregateUsageStats(start, end) ?: return emptyList()
            val pm = context.packageManager
            val selfPkg = context.packageName
            stats.values
                .filter { it.totalTimeInForeground >= 60_000L && isUserFacingApp(pm, it.packageName, selfPkg) }
                .groupBy { it.packageName }
                .map { (pkg, entries) -> pkg to entries.sumOf { it.totalTimeInForeground } }
                .sortedByDescending { it.second }
        } catch (_: Exception) {
            emptyList()
        }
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
