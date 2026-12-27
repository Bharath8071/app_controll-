package com.bharath.focusguard

import android.app.Application
import androidx.work.*
import com.bharath.focusguard.data.local.AppDatabase
import com.bharath.focusguard.data.local.entities.MonitoredApp
import com.bharath.focusguard.service.DailyResetWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class FocusGuardApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        com.bharath.focusguard.ui.theme.KatonThemeState.darkTheme =
            com.bharath.focusguard.data.prefs.UserPreferences.isDarkThemeSync(this)
        scheduleDailyResetWorker()
        seedDefaultMonitoredApps()
        // No service to start here anymore — FocusGuardAccessibilityService
        // is started/stopped by the OS itself once the user enables it under
        // Settings > Accessibility, independent of this app process.
    }

    private fun seedDefaultMonitoredApps() {
        appScope.launch {
            val dao = AppDatabase.getInstance(this@FocusGuardApp).monitoredAppDao()
            if (dao.getByPackage(INSTAGRAM_PACKAGE) == null) {
                dao.upsert(
                    MonitoredApp(
                        packageName = INSTAGRAM_PACKAGE,
                        displayName = "Instagram",
                        dailyBudgetMinutes = 60,
                        isEnabled = true
                    )
                )
            }
            if (dao.getByPackage(YOUTUBE_PACKAGE) == null) {
                dao.upsert(
                    MonitoredApp(
                        packageName = YOUTUBE_PACKAGE,
                        displayName = "YouTube",
                        dailyBudgetMinutes = 60,
                        isEnabled = true
                    )
                )
            }
        }
    }

    private fun scheduleDailyResetWorker() {
        // BUG-009 fix: Changed from 15 minutes (96 runs/day!) to 1 day.
        // Old 15-min interval was the WorkManager minimum, chosen unnecessarily.
        // BUG-A1 fix: Add constraints so WorkManager doesn't silently skip runs on MIUI/Doze.
        // setRequiresBatteryNotLow(false) means the job runs even on low battery (we want it).
        val constraints = Constraints.Builder().setRequiresBatteryNotLow(false).build()
        val request = PeriodicWorkRequestBuilder<DailyResetWorker>(1, TimeUnit.DAYS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "daily_reset",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    companion object {
        const val INSTAGRAM_PACKAGE = "com.instagram.android"
        const val YOUTUBE_PACKAGE = "com.google.android.youtube"
    }
}
