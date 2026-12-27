package com.bharath.focusguard.ui.gate

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import com.bharath.focusguard.data.local.AppDatabase
import com.bharath.focusguard.data.local.entities.NotionTask
import com.bharath.focusguard.service.FocusGuardAccessibilityService
import com.bharath.focusguard.ui.overlay.ChecklistScreen
import com.bharath.focusguard.ui.overlay.TimePickerScreen
import com.bharath.focusguard.ui.theme.SketchTheme
import kotlinx.coroutines.*

/**
 * Activity Mode gate screen.
 *
 * Opened by FocusGuardAccessibilityService in Activity Mode (the sole gating mode).
 * Shows the same ChecklistScreen → TimePickerScreen flow as the overlay.
 *
 * On time picked:
 *   1. Sends ACTION_SESSION_START broadcast → service calls startSession().
 *   2. Auto-launches the monitored app.
 *   3. Finishes itself.
 *
 * On dismiss / back (no pick):
 *   - Goes to home screen. The monitored app stays blocked.
 */
class GateActivity : ComponentActivity() {

    private val activityScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.bharath.focusguard.data.prefs.UserPreferences.applyWindowTheme(this)

        val pkg         = intent.getStringExtra(FocusGuardAccessibilityService.EXTRA_PKG) ?: run { goHome(); return }
        val minutesLeft = intent.getIntExtra(FocusGuardAccessibilityService.EXTRA_MINUTES, 0).coerceAtLeast(1)
        val appName     = intent.getStringExtra(FocusGuardAccessibilityService.EXTRA_APP_NAME) ?: pkg

        val db = AppDatabase.getInstance(applicationContext)
        val prefs = com.bharath.focusguard.data.prefs.UserPreferences(applicationContext)

        setContent {
            SketchTheme {
                var showPicker by remember { mutableStateOf(false) }
                var tasks by remember { mutableStateOf<List<NotionTask>>(emptyList()) }
                var source by remember { mutableStateOf("local") }
                var dailyBudget by remember { mutableIntStateOf(0) }
                var usedToday by remember { mutableIntStateOf(0) }

                // Load top-3 tasks based on Notes tab toggle (Local vs Notion) & today's usage
                LaunchedEffect(Unit) {
                    val (activeSource, cached, budget, used) = withContext(Dispatchers.IO) {
                        val src = prefs.getChecklistSource()
                        val list = if (src == "local") {
                            prefs.getTopLocalGateTasks()
                        } else {
                            db.notionTaskDao().getTopPriorityOnce()
                        }
                        val monitored = db.monitoredAppDao().getByPackage(pkg)
                        val b = monitored?.dailyBudgetMinutes ?: 0
                        val u = (b - minutesLeft).coerceAtLeast(0)
                        listOf(src, list, b, u)
                    }
                    @Suppress("UNCHECKED_CAST")
                    val cachedList = cached as List<NotionTask>
                    source = activeSource as String
                    tasks = cachedList
                    dailyBudget = budget as Int
                    usedToday = used as Int

                    // Background Notion sync (best-effort) when Notion mode is selected
                    if (source == "notion") {
                        withContext(Dispatchers.IO) {
                            try {
                                val token = prefs.getToken()
                                val dbId  = prefs.getDatabaseId()
                                if (token.isNotBlank() && dbId.isNotBlank()) {
                                    com.bharath.focusguard.data.remote.NotionRepository(
                                        api = com.bharath.focusguard.data.remote.NotionClient.create(token),
                                        dao = db.notionTaskDao(),
                                        databaseId = dbId
                                    ).syncTasksFromNotion()
                                    val updated = db.notionTaskDao().getTopPriorityOnce()
                                    withContext(Dispatchers.Main) { tasks = updated }
                                }
                            } catch (_: Exception) {}
                        }
                    }
                }

                if (!showPicker) {
                    ChecklistScreen(
                        appName  = appName,
                        tasks    = tasks,
                        onToggle = { task, checked ->
                            tasks = tasks.map {
                                if (it.notionPageId == task.notionPageId) it.copy(isChecked = checked) else it
                            }
                            activityScope.launch(Dispatchers.IO) {
                                if (source == "local") {
                                    prefs.setLocalTaskChecked(task.notionPageId, checked)
                                } else {
                                    db.notionTaskDao().setChecked(task.notionPageId, checked)
                                }
                            }
                        },
                        onContinue = { showPicker = true },
                        onGoHome   = { goHome() },
                        minutesUsedToday = usedToday,
                        dailyBudgetMinutes = dailyBudget,
                    )
                } else {
                    TimePickerScreen(
                        appName     = appName,
                        minutesLeft = minutesLeft,
                        onPicked    = { minutes -> startSessionAndLaunch(pkg, minutes) },
                        onGoHome    = { goHome() }
                    )
                }
            }
        }
    }

    override fun onBackPressed() {
        goHome()
    }

    private fun startSessionAndLaunch(pkg: String, minutes: Int) {
        val broadcast = Intent(FocusGuardAccessibilityService.ACTION_SESSION_START).apply {
            setPackage(packageName)
            putExtra(FocusGuardAccessibilityService.EXTRA_PKG, pkg)
            putExtra(FocusGuardAccessibilityService.EXTRA_MINUTES, minutes)
        }
        sendBroadcast(broadcast)

        try {
            val launchIntent = packageManager.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launchIntent)
            }
        } catch (e: Exception) {
            android.util.Log.e("GateActivity", "Failed to launch $pkg", e)
        }

        finish()
    }

    private fun goHome() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        activityScope.cancel()
    }
}
