package com.bharath.focusguard.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.bharath.focusguard.data.local.AppDatabase
import com.bharath.focusguard.data.local.entities.DailyUsage
import com.bharath.focusguard.data.local.entities.MonitoredApp
import com.bharath.focusguard.data.local.entities.SessionState
import com.bharath.focusguard.data.prefs.CooldownManager
import com.bharath.focusguard.data.prefs.UserPreferences
import com.bharath.focusguard.ui.gate.GateActivity
import com.bharath.focusguard.util.InstagramReelDetector
import com.bharath.focusguard.util.NotificationHelper
import com.bharath.focusguard.util.PermissionUtils
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil

/**
 * Tracks an active session in memory, including notification flags for 30-second
 * closing alerts and per-minute emergency countdown notifications.
 */
data class ActiveSessionInfo(
    val packageName: String,
    val sessionLengthMinutes: Int,
    val targetForegroundMs: Long = sessionLengthMinutes * 60_000L,
    var elapsedForegroundMs: Long = 0L,
    var minutesDeducted: Int = 0,
    val isEmergency: Boolean = false,
    var hasNotifiedClosingWarning: Boolean = false,
    val notifiedEmergencyMinutes: MutableSet<Int> = mutableSetOf()
) {
    val remainingForegroundMs: Long
        get() = (targetForegroundMs - elapsedForegroundMs).coerceAtLeast(0L)
}

/**
 * FocusGuard Core Engine.
 *
 * Full-screen App Blocker & Session Enforcer:
 *  - When user leaves a monitored app -> overlay is IMMEDIATELY removed so keyboards & other apps work 100% free.
 *  - When session timer expires -> enforces standard 10-minute cooldown blocker, FORCIBLY EXITS the monitored app to Home, and notifies user.
 *  - During active sessions:
 *      * Sub-func 1: Sends 30-second closing warning notification.
 *      * Sub-func 2: In 5-minute emergency sessions, notifies every minute with remaining time.
 *  - When daily budget is exhausted -> FORCIBLY EXITS the app to Home, showing full-screen Hard Block overlay.
 *  - Un-killable 1-second ticker on Main Looper ensures timers fire with second-level precision, immune to system interruptions.
 */
class FocusGuardAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private lateinit var db: AppDatabase
    private lateinit var overlayManager: OverlayManager
    private lateinit var cooldownManager: CooldownManager
    private lateinit var prefs: UserPreferences
    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * In-memory mirror of UserPreferences.controllerEnabled, kept in sync via a reactive Flow.
     * Checked on every accessibility event (O(1), zero IO).
     * Defaults to true so no blocking is skipped before the first prefs read completes.
     */
    @Volatile
    private var controllerActive: Boolean = true

    /** Tracks which package is currently in the foreground. */
    @Volatile
    private var currentForegroundPkg: String? = null

    /** Tracks the last monitored app package that was opened. */
    @Volatile
    private var lastMonitoredPkg: String? = null

    /** In-memory map of active session package -> ActiveSessionInfo. */
    private val activeSessionMap = ConcurrentHashMap<String, ActiveSessionInfo>()
    private val pendingReelCloseMap = ConcurrentHashMap<String, InstagramReelDetector.PendingReelClose>()
    @Volatile private var lastReelCheckMillis: Long = 0L

    /** Timestamp when exit to home was triggered, used to suppress re-entrant events from the dying monitored app. */
    @Volatile
    private var lastExitToHomeTimeMillis = 0L

    @Volatile
    private var exitingFromPackage: String? = null

    /** In-memory set of enabled monitored package names for instant zero-DB checks. */
    private val enabledMonitoredPackages = ConcurrentHashMap.newKeySet<String>()

    /** In-memory set of known launcher package names. */
    private val launcherPackages = ConcurrentHashMap.newKeySet<String>()

    @Volatile private var wasWindowActive: Boolean = false
    @Volatile private var lastWindowName: String = "Block"

    /** Receives session-start signals from GateActivity (Activity Mode). */
    private val sessionStartReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_SESSION_START) return
            val pkg     = intent.getStringExtra(EXTRA_PKG) ?: return
            val minutes = intent.getIntExtra(EXTRA_MINUTES, 0)
            if (minutes <= 0) return
            serviceScope.launch {
                val monitored = db.monitoredAppDao().getByPackage(pkg) ?: return@launch
                startSession(monitored, minutes)
            }
        }
    }

    private fun markExitingToHome(pkg: String? = null) {
        lastExitToHomeTimeMillis = System.currentTimeMillis()
        exitingFromPackage = pkg ?: currentForegroundPkg ?: lastMonitoredPkg
        lastMonitoredPkg = null
        currentForegroundPkg = null
    }

    private fun clearExitingToHome() {
        lastExitToHomeTimeMillis = 0L
        exitingFromPackage = null
    }

    private fun isTransitioningToHome(forPkg: String? = null): Boolean {
        if (lastExitToHomeTimeMillis == 0L) return false
        val elapsed = System.currentTimeMillis() - lastExitToHomeTimeMillis
        if (elapsed >= 400L) {
            clearExitingToHome()
            return false
        }
        if (forPkg != null && exitingFromPackage != null) {
            return forPkg == exitingFromPackage
        }
        return true
    }

    /** 1-second ticker running on the Main Looper */
    private val timerRunnable = object : Runnable {
        override fun run() {
            checkActiveSessions()
            mainHandler.postDelayed(this, 1000L)
        }
    }

    /**
     * Fix-OEM-3: Refresh launcher package cache every 5 minutes.
     * A one-time cache at startup goes stale if the user changes their default launcher
     * (common on Samsung, Xiaomi where third-party launchers are swapped at runtime).
     */
    private val launcherRefreshRunnable = object : Runnable {
        override fun run() {
            refreshLauncherPackages()
            mainHandler.postDelayed(this, 5 * 60_000L)
        }
    }

    /** BroadcastReceiver to dismiss any active overlay immediately when screen turns off. */
    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                overlayManager.hideAll()
                if (pendingReelCloseMap.isNotEmpty()) {
                    pendingReelCloseMap.keys.toList().forEach { finalizeExpiredSession(it) }
                }
            }
        }
    }

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    // Lifecycle
    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    override fun onServiceConnected() {
        super.onServiceConnected()
        db = AppDatabase.getInstance(applicationContext)
        cooldownManager = CooldownManager.getInstance(applicationContext)
        prefs = UserPreferences(applicationContext)
        NotificationHelper.createNotificationChannel(applicationContext)

        // Fix-OEM-1 + Fix-API34: Start as a foreground service so OEM process killers
        // (Xiaomi, Oppo, Vivo, Realme) treat this service as user-facing and won't
        // silently terminate it mid-session.
        // On API 29+ we must pass the foregroundServiceType declared in the manifest.
        // On API 34+ omitting the type throws ForegroundServiceStartNotAllowedException.
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NotificationHelper.NOTIF_ID_FOREGROUND,
                    NotificationHelper.buildForegroundNotification(applicationContext),
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(
                    NotificationHelper.NOTIF_ID_FOREGROUND,
                    NotificationHelper.buildForegroundNotification(applicationContext)
                )
            }
        } catch (e: Exception) {
            android.util.Log.e("FocusGuard", "Failed to start foreground", e)
        }

        if (!::overlayManager.isInitialized) {
            overlayManager = OverlayManager(this).also { manager ->
                manager.onEmergencyExtend = { app -> grantEmergencyExtend(app) }
                manager.onGoHomeAction = { pkg -> exitToHome(pkg) }
            }
        } else {
            // Reconnected without a full service destroy: a window from the
            // previous connection may still be attached, so clear it first.
            try { overlayManager.hideAll() } catch (_: Exception) {}
        }
        // BUG-S5 fix: Removed false-positive tamper-lock trigger.
        // TYPE_ACCESSIBILITY_OVERLAY (used in OverlayManager) does NOT require SYSTEM_ALERT_WINDOW;
        // it is automatically granted to accessibility services. Showing the lock screen here
        // incorrectly blocked users on OEMs that delay granting overlay permission at boot.

        try {
            val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(screenOffReceiver, filter, RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(screenOffReceiver, filter)
            }
        } catch (e: Exception) {
            android.util.Log.e("FocusGuard", "Failed to register screenOffReceiver", e)
        }

        // Register session-start receiver (Activity Mode: GateActivity signals session pick)
        try {
            val sessionFilter = IntentFilter(ACTION_SESSION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(sessionStartReceiver, sessionFilter, RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(sessionStartReceiver, sessionFilter)
            }
        } catch (e: Exception) {
            android.util.Log.e("FocusGuard", "Failed to register sessionStartReceiver", e)
        }

        // Initialize launcher cache; also schedule periodic refresh (Fix-OEM-3)
        refreshLauncherPackages()
        mainHandler.removeCallbacks(launcherRefreshRunnable)
        mainHandler.postDelayed(launcherRefreshRunnable, 5 * 60_000L)

        // Cache enabled monitored apps in memory via reactive Flow
        serviceScope.launch {
            try {
                db.monitoredAppDao().getEnabledApps().collect { apps ->
                    enabledMonitoredPackages.clear()
                    enabledMonitoredPackages.addAll(apps.map { it.packageName })
                }
            } catch (e: Exception) {
                android.util.Log.e("FocusGuard", "Failed to collect enabled apps", e)
            }
        }

        // Mirror controller enabled state into the fast in-memory flag (O(1) per accessibility event)
        serviceScope.launch {
            try {
                prefs.controllerEnabled.collect { enabled ->
                    controllerActive = enabled
                    if (enabled) {
                        // Controller was just re-enabled; make sure overlay is dismissed if we
                        // are not in a monitored app right now.
                        val livePkg = getLiveForegroundPackage()
                        if (livePkg == null || !enabledMonitoredPackages.contains(livePkg)) {
                            withContext(Dispatchers.Main) { overlayManager.hideAll() }
                        }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("FocusGuard", "Failed to collect controllerEnabled", e)
            }
        }

        // Auto-re-enable at 01:00 AM: check logical focus day immediately and every 60s.
        serviceScope.launch {
            while (true) {
                try {
                    if (!controllerActive) {
                        val disabledDate = prefs.disabledUntilDate.first()
                        if (disabledDate.isNotEmpty() && com.bharath.focusguard.util.WindowLogic.focusDayKey() != disabledDate) {
                            android.util.Log.i("FocusGuard", "1:00 AM passed - auto-reviving App Controller")
                            prefs.enableController()
                            withContext(Dispatchers.Main) {
                                showToast("App Controller revived for the new day")
                            }
                        }
                    }

                    val todayKey = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
                    val lastReset = prefs.getLastBudgetResetDate()
                    if (lastReset.isEmpty()) {
                        prefs.setLastBudgetResetDate(todayKey)
                    } else if (lastReset != todayKey) {
                        val defaultMins = prefs.getDefaultDailyBudgetMinutes()
                        db.monitoredAppDao().resetAllBudgets(defaultMins)
                        prefs.setLastBudgetResetDate(todayKey)
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.e("FocusGuard", "Failed 1 AM auto-revive check", e)
                }
                kotlinx.coroutines.delay(60_000L)
            }
        }

        // Restore any active sessions from Room DB
        serviceScope.launch {
            try {
                val now = System.currentTimeMillis()
                val activeList = db.sessionStateDao().getAllActive()
                for (s in activeList) {
                    val targetMs = s.sessionLengthMinutes * 60_000L
                    if (s.elapsedForegroundMs < targetMs) {
                        val remainingMs = targetMs - s.elapsedForegroundMs
                        val alreadyPastWarning = remainingMs <= 30_000L
                        activeSessionMap[s.packageName] = ActiveSessionInfo(
                            packageName = s.packageName,
                            sessionLengthMinutes = s.sessionLengthMinutes,
                            targetForegroundMs = targetMs,
                            elapsedForegroundMs = s.elapsedForegroundMs,
                            minutesDeducted = (s.elapsedForegroundMs / 60_000L).toInt(),
                            isEmergency = false,
                            hasNotifiedClosingWarning = alreadyPastWarning
                        )
                    } else {
                        db.sessionStateDao().endSession(s.packageName)
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("FocusGuard", "Failed to restore active sessions", e)
            }
        }

        // Start 1-second ticker
        mainHandler.removeCallbacks(timerRunnable)
        mainHandler.post(timerRunnable)
    }

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    // Event Processing
    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Accept both STATE_CHANGED (primary) and CONTENT_CHANGED (OEM fallback for Samsung/Xiaomi).
        // Some OEM ROMs deliver CONTENT_CHANGED instead of STATE_CHANGED on in-app navigation.
        val eventType = event?.eventType ?: return
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED) return

        val newPkg = event.packageName?.toString() ?: return

        // Fast-path: TYPE_VIEW_SCROLLED is only needed during an active Instagram Reels grace window.
        val hasPendingReel = pendingReelCloseMap.containsKey(InstagramReelDetector.INSTAGRAM_PACKAGE)
        if (eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            if (hasPendingReel && newPkg == InstagramReelDetector.INSTAGRAM_PACKAGE) {
                evaluatePendingReelClose(event)
            }
            return
        }

        // If waiting for the current Instagram Reel to finish, detect leaving Instagram or Reel change.
        if (hasPendingReel && !isIgnoredTransientPackage(newPkg)) {
            if (newPkg != InstagramReelDetector.INSTAGRAM_PACKAGE) {
                finalizeExpiredSession(InstagramReelDetector.INSTAGRAM_PACKAGE)
            } else {
                val nowMs = System.currentTimeMillis()
                if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || nowMs - lastReelCheckMillis >= 120L) {
                    lastReelCheckMillis = nowMs
                    evaluatePendingReelClose(event)
                }
            }
        }

        // For CONTENT_CHANGED: only process if the source package actually changed foreground.
        // This prevents excessive re-triggers from scroll/text events within the same app.
        if (eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            newPkg == currentForegroundPkg) return

        // 0. Master switch â€” if the controller is disabled, dismiss any active overlay and skip blocking.
        if (!controllerActive) {
            serviceScope.launch(Dispatchers.Main) { overlayManager.hideAll() }
            return
        }

        // 1. If screen is locked or keyguard active, dismiss overlay immediately so user is never trapped on lockscreen
        val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (keyguardManager?.isKeyguardLocked == true) {
            currentForegroundPkg = newPkg
            lastMonitoredPkg = null
            clearExitingToHome()
            overlayManager.hideAll()
            return
        }

        // 2. Ignore transient system packages (keyboards, system status bar, notifications, volume panels, overlays)
        if (isIgnoredTransientPackage(newPkg)) {
            return
        }

        // 3. User reached the launcher / home screen! Transition to home is 100% complete!
        if (isLauncherPackage(newPkg)) {
            clearExitingToHome()
            currentForegroundPkg = newPkg
            lastMonitoredPkg = null
            serviceScope.launch(Dispatchers.Main) {
                overlayManager.hideAll()
            }
            return
        }

        // 4. If transitioning to home, ONLY suppress immediate re-entrant echo events
        // from the specific package that was just exited (during the brief < 400ms transition window).
        if (isTransitioningToHome(newPkg)) {
            return
        }

        // Transition is done or this is a fresh user interaction
        clearExitingToHome()
        currentForegroundPkg = newPkg

        serviceScope.launch {
            val monitored = db.monitoredAppDao().getByPackage(newPkg)
            if (monitored == null || !monitored.isEnabled) {
                // User navigated to a non-monitored app
                withContext(Dispatchers.Main) {
                    overlayManager.hideAll()
                }
                return@launch
            }

            // User IS in a monitored app!
            lastMonitoredPkg = newPkg
            handleMonitoredAppEntered(monitored)
        }
    }

    /**
     * Checks if a package belongs to transient system UI, heads-up notifications,
     * keyboards, or system dialogs across various Android OEM vendors (Samsung, Xiaomi,
     * OnePlus, Oppo, Vivo, Motorola, Pixel).
     */
    private fun isIgnoredTransientPackage(pkg: String): Boolean {
        if (pkg == packageName) return true
        if (pkg == "android") return true
        val lower = pkg.lowercase(Locale.ROOT)
        // BUG-S6 fix: Use precise prefix/suffix checks for OEM transient packages instead
        // of broad substrings. The old `contains("edge")` matched Microsoft Edge (com.microsoft.emmx)
        // and `contains("overlay")` matched legitimate apps with "overlay" in their name.
        // Now we match known OEM system UI packages by exact prefix where possible.
        return lower.contains("systemui") ||
                lower.contains("notification") ||
                lower.startsWith("com.samsung.android.edge") ||
                lower.startsWith("com.sec.android.app.quickpanel") ||
                lower.startsWith("com.miui.systemui") ||
                lower.startsWith("com.oppo.systemui") ||
                lower.startsWith("com.vivo.systemui") ||
                lower.startsWith("com.realme.systemui") ||
                lower.contains("inputmethod") ||
                lower.contains("keyboard") ||
                lower.contains("honeyboard") ||
                lower.contains("swiftkey") ||
                lower.contains("gboard") ||
                lower.contains("ime") ||
                lower.contains("sogou") ||
                lower.contains("baidu") ||
                lower.contains("permissioncontroller") ||
                lower.contains("gms") ||
                lower.contains("smartcapture") ||
                lower.contains("screenshot") ||
                lower.contains("gametools") ||
                lower.contains("sidepanel") ||
                lower.contains("volume") ||
                lower.contains("toast") ||
                lower.contains("autofill") ||
                lower.contains("facemoji")
    }

    private fun refreshLauncherPackages() {
        try {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val allLaunchers = packageManager.queryIntentActivities(homeIntent, 0)
            launcherPackages.clear()
            launcherPackages.addAll(allLaunchers.mapNotNull { it.activityInfo?.packageName })
        } catch (e: Exception) {
            android.util.Log.e("FocusGuard", "Failed to query launcher packages", e)
        }
    }

    private fun isLauncherPackage(pkg: String): Boolean {
        if (pkg.isBlank()) return false
        if (launcherPackages.contains(pkg)) return true
        val lower = pkg.lowercase(Locale.ROOT)
        if (lower.contains("nexuslauncher") ||
            lower.contains("quickstep") ||
            lower.contains("trebuchet") ||
            lower.contains("launcher")) {
            launcherPackages.add(pkg)
            return true
        }
        return false
    }

    /**
     * Accurately determines the live foreground package from active accessibility windows,
     * falling back to currentForegroundPkg.
     */
    private fun getLiveForegroundPackage(): String? {
        try {
            val rootPkg = rootInActiveWindow?.packageName?.toString()
            if (rootPkg != null) return rootPkg
        } catch (e: Exception) {
        }
        try {
            val focusedPkg = windows?.firstOrNull { it.isFocused }?.root?.packageName?.toString()
            if (focusedPkg != null) return focusedPkg
        } catch (e: Exception) {
        }
        return currentForegroundPkg
    }

    /**
     * Accurately determines if the target app is currently visible or focused on the screen,
     * querying live active windows directly from Android Window Manager.
     */
    private fun isAppInForeground(pkg: String): Boolean {
        try {
            val rootPkg = rootInActiveWindow?.packageName?.toString()
            if (rootPkg == pkg) return true
        } catch (e: Exception) {
        }
        if (currentForegroundPkg == pkg || lastMonitoredPkg == pkg) return true
        try {
            val hasWindow = windows?.any { it.root?.packageName?.toString() == pkg } == true
            if (hasWindow) return true
        } catch (e: Exception) {
        }
        return false
    }

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    // Core: handleMonitoredAppEntered
    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    private suspend fun handleMonitoredAppEntered(monitored: MonitoredApp) {
        val pkg   = monitored.packageName
        val now   = System.currentTimeMillis()
        val today = todayDateString()
        ensureUsageRow(pkg, today)

        // â”€â”€ NEW: Block window check (highest priority) â”€â”€
        val nowDt = java.time.LocalDateTime.now()
        val windows = try { db.blockWindowDao().getEnabledOnce() } catch (_: Exception) { emptyList() }
        val active = com.bharath.focusguard.util.WindowLogic.activeWindow(nowDt, windows)
        if (active != null) {
            val day = java.time.LocalDate.now().toEpochDay()
            val log = try { db.windowLogDao().get(active.id, day) } catch (_: Exception) { null }
            val breakUntil = log?.breakUntilEpochMs ?: 0L
            if (now >= breakUntil) {
                withContext(Dispatchers.Main) {
                    overlayManager.hideAll()
                    exitToHome(pkg)
                    showToast("🔒 " + monitored.displayName + " is blocked by " + (active.name.ifBlank { "Focus Window" }) + ".")
                }
                return
            }
        }

        val usage       = db.dailyUsageDao().get(pkg, today)
        val used        = usage?.minutesUsedToday ?: 0
        val minutesLeft = (monitored.dailyBudgetMinutes - used).coerceAtLeast(0)

        // â”€â”€ 0. Check Cooldown Blocker First! â”€â”€
        // Function 2: If the standard 10-minute cooldown is active, block app use immediately!
        // The user cannot use the app for the next 10 minutes even if they have remaining total time.
        val cooldownExpiresAt = cooldownManager.getCooldownExpiresAt(pkg)
        if (cooldownExpiresAt != null && now < cooldownExpiresAt) {
            withContext(Dispatchers.Main) {
                overlayManager.hideAll()
                exitToHome(pkg)
                showToast("⏸️ " + monitored.displayName + " is on a focus break.")
            }
            return
        }

        // â”€â”€ 1. Check if there's an ACTIVE, unexpired session window â”€â”€
        val session = db.sessionStateDao().getActive(pkg)
        val sessionTargetMs = (session?.sessionLengthMinutes ?: 0) * 60_000L
        if (session != null && session.elapsedForegroundMs < sessionTargetMs) {
            // App is unlocked for this session window! Hide overlay and let user use it.
            // BUG-S3 fix: Use putIfAbsent to atomically set only if absent, preventing
            // a concurrent coroutine from re-adding an already-expired session entry.
            activeSessionMap.putIfAbsent(pkg, ActiveSessionInfo(
                packageName = pkg,
                sessionLengthMinutes = session.sessionLengthMinutes,
                targetForegroundMs = sessionTargetMs,
                elapsedForegroundMs = session.elapsedForegroundMs,
                minutesDeducted = (session.elapsedForegroundMs / 60_000L).toInt(),
                isEmergency = false
            ))
            withContext(Dispatchers.Main) {
                overlayManager.hideAll()
            }
            return
        }

        // â”€â”€ 2. No valid active session. Clean up stale session row if any â”€â”€
        if (session != null) {
            db.sessionStateDao().endSession(pkg)
        }
        activeSessionMap.remove(pkg)

        // â”€â”€ 3. Prevent re-entrant window events from resetting Screen 2 back to Screen 1 â”€â”€
        if (overlayManager.isGating(pkg)) {
            return
        }

        // â”€â”€ 4. Prevent re-triggering block screen if already displayed â”€â”€
        if (overlayManager.isBlocking(pkg)) {
            return
        }

        // â”€â”€ 5. Check daily budget from DB â”€â”€
        withContext(Dispatchers.Main) {
            if (minutesLeft <= 0) {
                // Design change: no hard-block overlay — close app instantly to Home.
                overlayManager.hideAll()
                exitToHome(pkg)
                showToast("🔒 Daily limit reached for " + monitored.displayName + ".")
            } else {
                // Always use Activity Mode (GateActivity); session started via broadcast on pick.
                launchGateActivity(monitored, minutesLeft)
            }
        }
    }

    /**
     * Activity Mode helper: fires an Intent to open GateActivity.
     * GateActivity shows the same checklist + time-picker UI, then signals
     * the service via ACTION_SESSION_START broadcast when the user picks a duration.
     */
    private fun launchGateActivity(app: MonitoredApp, minutesLeft: Int) {
        try {
            val intent = Intent(this, GateActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_PKG, app.packageName)
                putExtra(EXTRA_MINUTES, minutesLeft)
                putExtra(EXTRA_APP_NAME, app.displayName)
            }
            startActivity(intent)
        } catch (e: Exception) {
            android.util.Log.e("FocusGuard", "Failed to launch GateActivity", e)
        }
    }

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    // Session Management
    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    /**
     * Starts an intentional session:
     * - Immediately allocates the chosen minutes to today's DB usage (upfront deduction).
     * - Persists sessionExpiresAtMillis so app remains unlocked until that exact time.
     * - Clears any existing cooldown for this app.
     * - Hides the overlay and registers session with the 1-second active ticker.
     */
    fun startSession(monitored: MonitoredApp, minutes: Int, isEmergency: Boolean = false) {
        val pkg = monitored.packageName
        cooldownManager.clearCooldown(pkg)
        NotificationHelper.cancelSessionNotification(applicationContext, pkg)

        serviceScope.launch {
            val now       = System.currentTimeMillis()
            val expiresAt = now + (minutes * 60_000L)
            val today     = todayDateString()

            // Ensure today's usage row exists, but do NOT deduct all minutes upfront;
            // actual foreground minutes are deducted as the user uses the app.
            ensureUsageRow(pkg, today)
            if (isEmergency) {
                try {
                    val day = java.time.LocalDate.now().toEpochDay()
                    val s = db.dailySummaryDao().get(day)
                    db.dailySummaryDao().upsert(
                        (s ?: com.bharath.focusguard.data.local.entities.DailySummary(dateEpochDay = day))
                            .copy(emergencyPassUsed = true)
                    )
                } catch (_: Exception) {}
            }

            // Persist session window
            db.sessionStateDao().upsert(
                SessionState(
                    packageName            = pkg,
                    sessionStartTimeMillis = now,
                    sessionLengthMinutes   = minutes,
                    sessionExpiresAtMillis = expiresAt,
                    lastResumedAtMillis    = now,
                    isActive               = true,
                    elapsedForegroundMs    = 0L
                )
            )

            // Register in in-memory 1-second active ticker with foreground-only tracking
            activeSessionMap[pkg] = ActiveSessionInfo(
                packageName            = pkg,
                sessionLengthMinutes   = minutes,
                targetForegroundMs     = minutes * 60_000L,
                elapsedForegroundMs    = 0L,
                minutesDeducted        = 0,
                isEmergency            = isEmergency
            )

            withContext(Dispatchers.Main) {
                // Remove overlay so user can use the app
                overlayManager.hideAll()

                val prefix = if (isEmergency) "⚡ Emergency Pass:" else ""
                showToast("$prefix ${monitored.displayName} unlocked for ${minutes}m")
                com.bharath.focusguard.widget.FocusGuardWidgetProvider.refreshAll(applicationContext)
            }
        }
    }

    /**
     * Checks all active sessions every 1000ms.
     * Guaranteed to fire promptly on the Main Looper.
     * Also checks and fires session closing warnings and emergency countdown notifications.
     */
    private fun checkActiveSessions() {
        // Master switch â€” skip all session enforcement when the controller is disabled
        if (!controllerActive) return

        // Phase 4: detect window end transitions for the "block ended" notification
        // getEnabledOnce() is a suspend function; must be called inside the coroutine.
        serviceScope.launch {
            try {
                val wins = db.blockWindowDao().getEnabledOnce()
                val w = com.bharath.focusguard.util.WindowLogic.activeWindow(java.time.LocalDateTime.now(), wins)
                val was = wasWindowActive
                wasWindowActive = w != null
                if (was && w == null) {
                    NotificationHelper.showBlockEnded(applicationContext, lastWindowName.ifBlank { "Block" })
                }
                if (w != null) lastWindowName = w.name
            } catch (_: Exception) {}
        }

        val now = System.currentTimeMillis()

        // Evaluate active Reels grace windows on each 1s tick (enforces 90s cap & catches missed scroll events)
        if (pendingReelCloseMap.isNotEmpty()) {
            for ((pkg, pending) in pendingReelCloseMap.toMap()) {
                if (now >= pending.deadlineMillis || !isAppInForeground(pkg)) {
                    finalizeExpiredSession(pkg)
                } else {
                    evaluatePendingReelClose(null)
                }
            }
        }

        val expiredPackages = mutableListOf<String>()
        val livePkg = getLiveForegroundPackage()
        val powerMgr = getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        val screenInteractive = powerMgr?.isInteractive != false

        for ((pkg, session) in activeSessionMap) {
            if (!screenInteractive || livePkg != pkg) continue

            session.elapsedForegroundMs += 1_000L
            val wholeMins = (session.elapsedForegroundMs / 60_000L).toInt()
            if (wholeMins > session.minutesDeducted) {
                val delta = wholeMins - session.minutesDeducted
                session.minutesDeducted = wholeMins
                val snapshotElapsed = session.elapsedForegroundMs
                serviceScope.launch {
                    val today = todayDateString()
                    ensureUsageRow(pkg, today)
                    db.dailyUsageDao().addMinutes(pkg, today, delta)
                    try {
                        val day = java.time.LocalDate.now().toEpochDay()
                        val inserted = db.appDailyDao().addMinutes(day, pkg, delta)
                        if (inserted == 0) {
                            db.appDailyDao().insertIgnore(
                                com.bharath.focusguard.data.local.entities.AppDaily(day, pkg, delta)
                            )
                        }
                        val s = db.dailySummaryDao().get(day)
                        db.dailySummaryDao().upsert(
                            (s ?: com.bharath.focusguard.data.local.entities.DailySummary(dateEpochDay = day))
                                .copy(usedMinutes = (s?.usedMinutes ?: 0) + delta)
                        )
                        val monitored = db.monitoredAppDao().getByPackage(pkg)
                        if (monitored != null) {
                            val left = monitored.dailyBudgetMinutes - ((db.dailyUsageDao().get(pkg, today)?.minutesUsedToday) ?: 0)
                            if (left == 5) NotificationHelper.showBudgetLow(applicationContext, monitored.displayName, pkg)
                        }
                        val existingState = db.sessionStateDao().getActive(pkg)
                        if (existingState != null) {
                            db.sessionStateDao().upsert(
                                existingState.copy(
                                    lastResumedAtMillis = now,
                                    elapsedForegroundMs = snapshotElapsed,
                                )
                            )
                        }
                    } catch (_: Exception) {}
                    withContext(Dispatchers.Main) {
                        com.bharath.focusguard.widget.FocusGuardWidgetProvider.refreshAll(applicationContext)
                    }
                }
            }

            val remainingMillis = session.remainingForegroundMs
            if (remainingMillis <= 0L) {
                expiredPackages.add(pkg)
                continue
            }

            if (!session.isEmergency && remainingMillis <= 30_000L && !session.hasNotifiedClosingWarning) {
                session.hasNotifiedClosingWarning = true
                serviceScope.launch {
                    val monitored = db.monitoredAppDao().getByPackage(pkg)
                    if (monitored != null) {
                        NotificationHelper.showClosingWarningNotification(
                            context = applicationContext,
                            appName = monitored.displayName,
                            packageName = pkg
                        )
                    }
                }
            }

            if (session.isEmergency) {
                val remainingMinutes = ceil(remainingMillis / 60_000.0).toInt().coerceIn(1, 4)
                if (remainingMinutes !in session.notifiedEmergencyMinutes) {
                    session.notifiedEmergencyMinutes.add(remainingMinutes)
                    serviceScope.launch {
                        val monitored = db.monitoredAppDao().getByPackage(pkg)
                        if (monitored != null) {
                            NotificationHelper.showEmergencyRemainingNotification(
                                context = applicationContext,
                                appName = monitored.displayName,
                                packageName = pkg,
                                minutesRemaining = remainingMinutes
                            )
                        }
                    }
                }
            }
        }

        // Secondary continuous defense: actively enforce protection for ANY monitored app in foreground
        // Guaranteed defense even if initial window state change event was dropped or missed.
        // Uses in-memory enabledMonitoredPackages check (O(1), zero DB query overhead for unmonitored apps)
        // so it can safely execute EVERY 1 second without delay.
        if (!isTransitioningToHome()) {
            val livePkg = getLiveForegroundPackage()
            if (livePkg != null && enabledMonitoredPackages.contains(livePkg) && !isIgnoredTransientPackage(livePkg) && !isLauncherPackage(livePkg)) {
                val hasActiveSession = activeSessionMap.containsKey(livePkg)
                val hasPendingReel = pendingReelCloseMap.containsKey(livePkg)
                val isOverlayActive = overlayManager.isBlocking(livePkg) || overlayManager.isGating(livePkg)

                if (!hasActiveSession && !hasPendingReel && !isOverlayActive) {
                    serviceScope.launch {
                        val monitored = db.monitoredAppDao().getByPackage(livePkg)
                        if (monitored != null && monitored.isEnabled) {
                            // Phase 3: window check each tick so a window starting mid-use blocks immediately.
                            val wins = try { db.blockWindowDao().getEnabledOnce() } catch (_: Exception) { emptyList() }
                            if (com.bharath.focusguard.util.WindowLogic.activeWindow(java.time.LocalDateTime.now(), wins) != null) {
                                handleMonitoredAppEntered(monitored)
                                return@launch
                            }
                            val session = db.sessionStateDao().getActive(livePkg)
                            val targetMs = (session?.sessionLengthMinutes ?: 0) * 60_000L
                            if (session != null && session.elapsedForegroundMs < targetMs) {
                                activeSessionMap[livePkg] = ActiveSessionInfo(
                                    packageName = livePkg,
                                    sessionLengthMinutes = session.sessionLengthMinutes,
                                    targetForegroundMs = targetMs,
                                    elapsedForegroundMs = session.elapsedForegroundMs,
                                    minutesDeducted = (session.elapsedForegroundMs / 60_000L).toInt(),
                                    isEmergency = false
                                )
                            } else {
                                handleMonitoredAppEntered(monitored)
                            }
                        }
                    }
                }
            }
        }

        for (pkg in expiredPackages) {
            activeSessionMap.remove(pkg)
        }

        for (pkg in expiredPackages) {
            onTimerExpired(pkg)
        }
    }

    /**
     * Evaluates an active Instagram Reels grace window against the current Accessibility tree.
     * Closes Instagram and starts the 10-minute cooldown as soon as a new Reel opens,
     * the user leaves Reels, or the 90-second safety cap expires.
     */
    private fun evaluatePendingReelClose(event: AccessibilityEvent?) {
        val pkg = InstagramReelDetector.INSTAGRAM_PACKAGE
        val current = pendingReelCloseMap[pkg] ?: return
        val now = System.currentTimeMillis()
        val snapshot = InstagramReelDetector.inspectActiveWindow(rootInActiveWindow, event)
        val updated = InstagramReelDetector.backfillBaseline(current, snapshot)
        if (updated != current) {
            pendingReelCloseMap[pkg] = updated
        }
        val decision = InstagramReelDetector.evaluateTransition(updated, snapshot, now)
        if (decision != InstagramReelDetector.ReelDecision.WAIT) {
            finalizeExpiredSession(pkg)
        }
    }

    /**
     * Called when the session countdown reaches 0.
     * If the user is actively watching an Instagram Reel, silently lets the current Reel finish
     * and closes Instagram when a new Reel opens (or on leaving Reels / 90s cap).
     */
    private fun onTimerExpired(pkg: String) {
        activeSessionMap.remove(pkg)
        NotificationHelper.cancelSessionNotification(applicationContext, pkg)

        if (pkg == InstagramReelDetector.INSTAGRAM_PACKAGE && isAppInForeground(pkg)) {
            val snapshot = InstagramReelDetector.inspectActiveWindow(rootInActiveWindow, null)
            if (snapshot.inReelsPlayer) {
                val now = System.currentTimeMillis()
                pendingReelCloseMap[pkg] = InstagramReelDetector.PendingReelClose(
                    packageName = pkg,
                    startedAtMillis = now,
                    deadlineMillis = now + InstagramReelDetector.MAX_GRACE_MILLIS,
                    initialPagerIndex = snapshot.pagerIndex,
                    initialSignature = snapshot.reelSignature,
                )
                return
            }
        }

        finalizeExpiredSession(pkg)
    }

    /**
     * Ends the session in Room, starts the standard 10-minute cooldown break,
     * forcibly exits the monitored app to Home if in foreground, and notifies the user.
     */
    private fun finalizeExpiredSession(pkg: String) {
        pendingReelCloseMap.remove(pkg)
        activeSessionMap.remove(pkg)
        NotificationHelper.cancelSessionNotification(applicationContext, pkg)

        // BUG-006 fix: Clear lastMonitoredPkg so isAppInForeground() can't return stale true
        // for a package the user left before the timer fired.
        if (lastMonitoredPkg == pkg) lastMonitoredPkg = null

        serviceScope.launch {
            db.sessionStateDao().endSession(pkg)

            val monitored   = db.monitoredAppDao().getByPackage(pkg) ?: return@launch
            val today       = todayDateString()
            val usage       = db.dailyUsageDao().get(pkg, today)
            val used        = usage?.minutesUsedToday ?: 0
            val minutesLeft = (monitored.dailyBudgetMinutes - used).coerceAtLeast(0)

            // Function 2: After the session time ends, block the app for standard 10 minutes!
            val cooldownExpiresAt = cooldownManager.startCooldown(pkg)

            withContext(Dispatchers.Main) {
                overlayManager.hideAll()

                val inMonitoredApp = isAppInForeground(pkg)
                if (inMonitoredApp) {
                    exitToHome(pkg)
                }

                if (minutesLeft <= 0) {
                    showToast("🔒 Time's up! Daily limit reached for " + monitored.displayName + ".")
                } else {
                    showToast("⏸️ 10-minute focus break started for " + monitored.displayName + ".")
                }
            }
        }
    }
    /**
     * Forcibly brings the user to the device's Home screen using multi-tier execution:
     * Tier 1: System Accessibility Global Action Home
     * Tier 2: Explicit Android Home Intent
     * Tier 3: Direct resolution and launch of the device's default launcher package
     * Tier 4: Delayed verification pass ensuring the user reached the Home screen
     */
    private fun exitToHome(pkg: String? = null) {
        markExitingToHome(pkg)
        overlayManager.hideAll()

        // Tier 1: System Accessibility Global Action Home
        performGlobalAction(GLOBAL_ACTION_HOME)

        // Tier 2: Explicit Android Home Intent
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        try {
            startActivity(home)
        } catch (e: Exception) {
            android.util.Log.e("FocusGuard", "Failed to start home activity", e)
        }

        // Tier 3: Direct Default Launcher launch intent fallback
        try {
            val resolveInfo = packageManager.resolveActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.MATCH_DEFAULT_ONLY
            )
            val launcherPkg = resolveInfo?.activityInfo?.packageName
            if (launcherPkg != null && launcherPkg != packageName) {
                val launchIntent = packageManager.getLaunchIntentForPackage(launcherPkg)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                if (launchIntent != null) {
                    startActivity(launchIntent)
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("FocusGuard", "Failed to launch default launcher", e)
        }

        // Tier 4: Re-verify after 350ms - ONLY if we are still transitioning to home
        mainHandler.postDelayed({
            try {
                if (isTransitioningToHome()) {
                    val currentPkg = rootInActiveWindow?.packageName?.toString()
                    if (currentPkg != null && !isIgnoredTransientPackage(currentPkg) && !isLauncherPackage(currentPkg)) {
                        performGlobalAction(GLOBAL_ACTION_HOME)
                    }
                }
            } catch (e: Exception) {
            }
        }, 350L)
    }

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    // Emergency Extension
    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    private fun grantEmergencyExtend(monitored: MonitoredApp) {        serviceScope.launch {
            val pkg   = monitored.packageName
            val today = todayDateString()
            ensureUsageRow(pkg, today)
            db.dailyUsageDao().markExtendUsed(pkg, today)
            // Starts emergency 5-min session with per-minute notifications
            startSession(monitored, 5, isEmergency = true)
        }
    }

    // â”€â”€ Phase 3: window break / leave-early / timing helpers â”€â”€
    @Suppress("unused")
    private fun takeWindowBreak(windowId: Long, day: Long) {
        serviceScope.launch {
            val existing = try { db.windowLogDao().get(windowId, day) } catch (_: Exception) { null }
            db.windowLogDao().upsert((existing ?: com.bharath.focusguard.data.local.entities.WindowLog(windowId = windowId, dateEpochDay = day))
                .copy(breaksUsed = (existing?.breaksUsed ?: 0) + 1, breakUntilEpochMs = System.currentTimeMillis() + 5 * 60_000L))
            withContext(Dispatchers.Main) { overlayManager.hideAll(); exitToHome(null); com.bharath.focusguard.widget.FocusGuardWidgetProvider.refreshAll(applicationContext) }
        }
    }

    @Suppress("unused")
    private fun leaveWindowEarly(windowId: Long, day: Long) {
        serviceScope.launch {
            val existing = try { db.windowLogDao().get(windowId, day) } catch (_: Exception) { null }
            db.windowLogDao().upsert((existing ?: com.bharath.focusguard.data.local.entities.WindowLog(windowId = windowId, dateEpochDay = day)).copy(endedEarly = true))
            try {
                val s = db.dailySummaryDao().get(day)
                db.dailySummaryDao().upsert((s ?: com.bharath.focusguard.data.local.entities.DailySummary(dateEpochDay = day)).copy(windowsEndedEarly = (s?.windowsEndedEarly ?: 0) + 1))
            } catch (_: Exception) {}
            withContext(Dispatchers.Main) { overlayManager.hideAll(); exitToHome(null); com.bharath.focusguard.widget.FocusGuardWidgetProvider.refreshAll(applicationContext) }
        }
    }

    private fun windowLengthMillis(w: com.bharath.focusguard.data.local.entities.BlockWindow): Long {
        val len = if (w.endMinute > w.startMinute) w.endMinute - w.startMinute else (1440 - w.startMinute) + w.endMinute
        return len * 60_000L
    }

    private fun windowEndMillis(w: com.bharath.focusguard.data.local.entities.BlockWindow, now: java.time.LocalDateTime): Long {
        val zone = java.time.ZoneId.systemDefault()
        return if (w.endMinute > w.startMinute || now.hour * 60 + now.minute >= w.startMinute) {
            now.toLocalDate().atTime(w.endMinute / 60, w.endMinute % 60).let {
                if (w.endMinute <= w.startMinute) it.plusDays(1) else it
            }.atZone(zone).toInstant().toEpochMilli()
        } else {
            now.toLocalDate().atTime(w.endMinute / 60, w.endMinute % 60).atZone(zone).toInstant().toEpochMilli()
        }
    }

    private fun windowElapsedMillis(w: com.bharath.focusguard.data.local.entities.BlockWindow, now: java.time.LocalDateTime): Long {
        val total = windowLengthMillis(w)
        val remaining = (windowEndMillis(w, now) - System.currentTimeMillis()).coerceAtLeast(0L)
        return (total - remaining).coerceIn(0L, total)
    }

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    // Helpers
    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    private suspend fun ensureUsageRow(pkg: String, today: String) {
        if (db.dailyUsageDao().get(pkg, today) == null) {
            db.dailyUsageDao().upsert(DailyUsage(packageName = pkg, date = today))
        }
    }

    private fun todayDateString(): String =
        // BUG-022 fix: Use Locale.US to ensure consistent yyyy-MM-dd keys across all device locales
        // (Locale.getDefault() can produce Hijri/Persian dates on Middle Eastern devices).
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun fmtTime(millis: Long): String =
        DateFormat.getTimeFormat(applicationContext).format(Date(millis))

    private fun showToast(message: String) {
        mainHandler.post { Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show() }
    }

    override fun onInterrupt() {
        // Intentionally keep activeSessionMap running so system accessibility interruptions
        // do not kill focus timers.
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (e: Exception) {
        }
        try {
            unregisterReceiver(sessionStartReceiver)
        } catch (e: Exception) {
        }
        mainHandler.removeCallbacks(timerRunnable)
        mainHandler.removeCallbacks(launcherRefreshRunnable)
        activeSessionMap.clear()
        // Remove any attached overlay window before the manager dies; otherwise
        // a full-screen checklist could outlive the service and become
        // unreachable (the classic "only a reboot dismisses it" bug).
        if (::overlayManager.isInitialized) {
            try { overlayManager.hideAll() } catch (_: Exception) {}
            overlayManager.cancelScope() // BUG-019 fix: cancel OverlayManager's coroutine scope
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        /** Broadcast action sent by GateActivity when user picks a session duration. */
        const val ACTION_SESSION_START = "com.bharath.focusguard.ACTION_SESSION_START"
        const val EXTRA_PKG            = "pkg"
        const val EXTRA_MINUTES        = "minutes"
        const val EXTRA_APP_NAME       = "appName"
    }
}
