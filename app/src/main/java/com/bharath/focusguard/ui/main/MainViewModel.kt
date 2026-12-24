package com.bharath.focusguard.ui.main

import android.app.Application
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bharath.focusguard.data.local.AppDatabase
import com.bharath.focusguard.data.local.entities.MonitoredApp
import com.bharath.focusguard.data.prefs.UserPreferences
import com.bharath.focusguard.data.remote.NotionClient
import com.bharath.focusguard.data.remote.NotionRepository
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class LocalChecklistSubItem(
    val id: String,
    val text: String,
    val done: Boolean = false,
)

data class LocalChecklistItem(
    val id: String,
    val text: String,
    val done: Boolean = false,
    val subItems: List<LocalChecklistSubItem> = emptyList(),
)

data class MonitoredAppUi(
    val app: MonitoredApp,
    val minutesUsedToday: Int
) {
    val minutesLeft: Int get() = (app.dailyBudgetMinutes - minutesUsedToday).coerceAtLeast(0)
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val prefs = UserPreferences(application)

    val monitoredApps: StateFlow<List<MonitoredAppUi>> = combine(
        db.monitoredAppDao().getAllApps(),
        db.dailyUsageDao().observeForDate(today())
    ) { apps, usage ->
        val usageMap = usage.associateBy { it.packageName }
        apps.map { app ->
            MonitoredAppUi(app, usageMap[app.packageName]?.minutesUsedToday ?: 0)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val notionToken = prefs.notionToken.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")
    val notionDatabaseId = prefs.notionDatabaseId.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    /**
     * Live state of the App Controller master switch.
     * Defaults to true (enabled). When disabled, the accessibility service skips all blocking.
     * Auto-re-enables at midnight (day rollover detected by the service's 1-second ticker).
     */
    val controllerEnabled: StateFlow<Boolean> =
        prefs.controllerEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    /**
     * Verdiqt Home theme preference.
     * false = White Studio (light, default), true = Dark Grid.
     */
    val katonDarkTheme: StateFlow<Boolean> =
        prefs.katonDarkTheme.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun setKatonDarkTheme(dark: Boolean) {
        viewModelScope.launch { prefs.setKatonDarkTheme(dark) }
    }

    val defaultDailyBudgetMinutes: StateFlow<Int> =
        prefs.defaultDailyBudgetMinutes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 30)

    fun setDefaultDailyBudgetMinutes(minutes: Int) {
        val clean = minutes.coerceIn(1, 1440)
        viewModelScope.launch {
            prefs.setDefaultDailyBudgetMinutes(clean)
            db.monitoredAppDao().resetAllBudgets(clean)
            prefs.setLastBudgetResetDate(today())
        }
    }

    /**
     * Toggles the controller on/off.
     * When turning OFF â†’ records today's date so the service auto-re-enables after midnight.
     * When turning ON  â†’ clears the disabled-date immediately.
     */
    fun setControllerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                prefs.enableController()
            } else {
                prefs.disableController(com.bharath.focusguard.util.WindowLogic.focusDayKey())
            }
        }
    }

    fun addApp(info: ApplicationInfo, pm: PackageManager, budgetMinutes: Int = 60) {
        viewModelScope.launch {
            db.monitoredAppDao().upsert(
                MonitoredApp(
                    packageName = info.packageName,
                    displayName = info.loadLabel(pm).toString(),
                    dailyBudgetMinutes = budgetMinutes,
                    isEnabled = true
                )
            )
        }
    }

    fun updateBudget(app: MonitoredApp, minutes: Int) {
        viewModelScope.launch {
            db.monitoredAppDao().upsert(app.copy(dailyBudgetMinutes = minutes.coerceAtLeast(1)))
        }
    }

    fun removeApp(app: MonitoredApp) {
        viewModelScope.launch { db.monitoredAppDao().delete(app) }
    }

    fun saveNotion(token: String, databaseId: String, onDone: () -> Unit) {
        viewModelScope.launch {
            prefs.setNotionCredentials(token, databaseId)
            if (token.isNotBlank() && databaseId.isNotBlank()) {
                NotionRepository(
                    api = NotionClient.create(token),
                    dao = db.notionTaskDao(),
                    databaseId = databaseId
                ).syncTasksFromNotion()
            }
            onDone()
        }
    }

    // â”€â”€ Phase 3 + 5: windows, summaries, streak â”€â”€
    val windows: StateFlow<List<com.bharath.focusguard.data.local.entities.BlockWindow>> =
        db.blockWindowDao().observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val summariesFlow = kotlinx.coroutines.flow.MutableStateFlow<List<com.bharath.focusguard.data.local.entities.DailySummary>>(emptyList())
    val streakDays: StateFlow<Int> = summariesFlow.combine(db.monitoredAppDao().getAllApps()) { sums, _ ->
        com.bharath.focusguard.util.WindowLogic.streak(sums)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    var weeklyAppMinutes by androidx.compose.runtime.mutableStateOf<List<com.bharath.focusguard.data.local.entities.AppDaily>>(emptyList())
        private set

    // â”€â”€ Phase 6: real phone-wide usage (optional permission; never queried when denied) â”€â”€
    var usageTop by androidx.compose.runtime.mutableStateOf<List<Pair<String, Long>>>(emptyList())
        private set

    /**
     * Real per-day phone usage for the analytics chart, same keys as AppDaily.
     * Empty when Usage Access is denied, in which case the chart falls back to
     * FocusGuard session minutes.
     */
    var weeklyRealUsage by androidx.compose.runtime.mutableStateOf<List<com.bharath.focusguard.data.local.entities.AppDaily>>(emptyList())
        private set

    /** Real phone-wide usage for today across all user apps (for the Home pie chart). */
    var todayPhoneUsage by androidx.compose.runtime.mutableStateOf<List<Pair<String, Long>>>(emptyList())
        private set

    fun loadUsageCard(app: android.app.Application) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            // Read the monitored packages from the DB instead of the UI state so
            // the very first onResume (before the flow is subscribed) still works.
            val packages = db.monitoredAppDao().getAllApps().first().map { it.packageName }.toSet()
            val rows = com.bharath.focusguard.util.UsageStatsHelper.queryLast7Days(app, packages)
            val todayAll = com.bharath.focusguard.util.UsageStatsHelper.queryTodayAllApps(app)
            val perDay = com.bharath.focusguard.util.UsageStatsHelper.queryLast7DaysPerDay(app, packages)
                .map {
                    com.bharath.focusguard.data.local.entities.AppDaily(
                        dateEpochDay = it.epochDay,
                        packageName = it.packageName,
                        minutes = it.minutes
                    )
                }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                usageTop = rows
                todayPhoneUsage = todayAll
                weeklyRealUsage = perDay
            }
        }
    }

    fun refreshStats() {
        viewModelScope.launch {
            val today = java.time.LocalDate.now()
            summariesFlow.value = db.dailySummaryDao().recent(30)
            weeklyAppMinutes = db.appDailyDao().since(today.minusDays(6).toEpochDay())
        }
    }

    fun saveWindow(w: com.bharath.focusguard.data.local.entities.BlockWindow, onDone: () -> Unit = {}) {
        viewModelScope.launch { db.blockWindowDao().upsert(w); onDone() }
    }
    fun deleteWindow(id: Long) { viewModelScope.launch { db.blockWindowDao().deleteById(id) } }

    fun blockNow(minutes: Int) {
        viewModelScope.launch {
            val until = System.currentTimeMillis() + minutes * 60_000L
            db.blockWindowDao().upsert(com.bharath.focusguard.data.local.entities.BlockWindow(
                name = "Focus block", daysMask = 127, startMinute = 0, endMinute = 0,
                enabled = true, oneOffUntilEpochMs = until))
        }
    }

    // ── Notes / Simple Single Checklist (Option 4: Nested + Swappable Priority) ──
    val checklistSource: StateFlow<String> =
        prefs.checklistSource.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "local")

    val localChecklist: StateFlow<List<LocalChecklistItem>> =
        prefs.localChecklistJson
            .map { parseLocalChecklist(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val notionTasks: StateFlow<List<com.bharath.focusguard.data.local.entities.NotionTask>> =
        db.notionTaskDao().getAll()
            .map { list -> list.sortedWith(compareBy({ it.priorityRank }, { -it.lastSyncedAt })) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    var isSyncingNotion by androidx.compose.runtime.mutableStateOf(false)
        private set

    fun setChecklistSource(source: String) {
        viewModelScope.launch { prefs.setChecklistSource(source) }
    }

    fun addLocalTask(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        updateLocalList { current ->
            current + LocalChecklistItem(id = UUID.randomUUID().toString(), text = clean)
        }
    }

    fun toggleLocalTask(id: String) {
        updateLocalList { current ->
            current.map { item -> if (item.id == id) item.copy(done = !item.done) else item }
        }
    }

    fun deleteLocalTask(id: String) {
        updateLocalList { current -> current.filterNot { it.id == id } }
    }

    fun swapLocalTask(fromIndex: Int, toIndex: Int) {
        updateLocalList { current ->
            if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) {
                current
            } else {
                current.toMutableList().apply {
                    val moved = removeAt(fromIndex)
                    add(toIndex, moved)
                }
            }
        }
    }

    fun addLocalSubTask(parentId: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        updateLocalList { current ->
            current.map { item ->
                if (item.id == parentId) {
                    item.copy(
                        subItems = item.subItems + LocalChecklistSubItem(
                            id = UUID.randomUUID().toString(),
                            text = clean,
                        )
                    )
                } else {
                    item
                }
            }
        }
    }

    fun toggleLocalSubTask(parentId: String, subId: String) {
        updateLocalList { current ->
            current.map { item ->
                if (item.id == parentId) {
                    item.copy(
                        subItems = item.subItems.map { sub ->
                            if (sub.id == subId) sub.copy(done = !sub.done) else sub
                        }
                    )
                } else {
                    item
                }
            }
        }
    }

    fun deleteLocalSubTask(parentId: String, subId: String) {
        updateLocalList { current ->
            current.map { item ->
                if (item.id == parentId) {
                    item.copy(subItems = item.subItems.filterNot { it.id == subId })
                } else {
                    item
                }
            }
        }
    }

    fun syncNotionTasks() {
        viewModelScope.launch {
            val token = prefs.getToken()
            val dbId = prefs.getDatabaseId()
            if (token.isBlank() || dbId.isBlank()) return@launch
            isSyncingNotion = true
            try {
                NotionRepository(
                    api = NotionClient.create(token),
                    dao = db.notionTaskDao(),
                    databaseId = dbId,
                ).syncTasksFromNotion()
            } finally {
                isSyncingNotion = false
            }
        }
    }

    fun toggleNotionTask(task: com.bharath.focusguard.data.local.entities.NotionTask) {
        viewModelScope.launch {
            val token = prefs.getToken()
            val dbId = prefs.getDatabaseId()
            val nextChecked = !task.isChecked
            if (token.isNotBlank() && dbId.isNotBlank()) {
                NotionRepository(
                    api = NotionClient.create(token),
                    dao = db.notionTaskDao(),
                    databaseId = dbId,
                ).setTaskChecked(task, nextChecked)
            } else {
                db.notionTaskDao().setChecked(task.notionPageId, nextChecked)
            }
        }
    }

    fun swapNotionTask(fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            val current = notionTasks.value.toMutableList()
            if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return@launch
            val moved = current.removeAt(fromIndex)
            current.add(toIndex, moved)
            val reindexed = current.mapIndexed { idx, task ->
                task.copy(priorityRank = idx + 1)
            }
            db.notionTaskDao().upsertAll(reindexed)
        }
    }

    private fun updateLocalList(transform: (List<LocalChecklistItem>) -> List<LocalChecklistItem>) {
        viewModelScope.launch {
            val current = parseLocalChecklist(prefs.localChecklistJson.first())
            val next = transform(current)
            prefs.setLocalChecklistJson(serializeLocalChecklist(next))
        }
    }

    private fun parseLocalChecklist(raw: String): List<LocalChecklistItem> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val subsArr = obj.optJSONArray("subItems") ?: JSONArray()
                    val subs = buildList {
                        for (j in 0 until subsArr.length()) {
                            val subObj = subsArr.optJSONObject(j) ?: continue
                            add(
                                LocalChecklistSubItem(
                                    id = subObj.optString("id", UUID.randomUUID().toString()),
                                    text = subObj.optString("text", ""),
                                    done = subObj.optBoolean("done", false),
                                )
                            )
                        }
                    }
                    add(
                        LocalChecklistItem(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            text = obj.optString("text", ""),
                            done = obj.optBoolean("done", false),
                            subItems = subs,
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeLocalChecklist(items: List<LocalChecklistItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("text", item.text)
            obj.put("done", item.done)
            val subsArr = JSONArray()
            item.subItems.forEach { sub ->
                val subObj = JSONObject()
                subObj.put("id", sub.id)
                subObj.put("text", sub.text)
                subObj.put("done", sub.done)
                subsArr.put(subObj)
            }
            obj.put("subItems", subsArr)
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun today(): String =
        // BUG-022 fix: Locale.US ensures consistent yyyy-MM-dd keys regardless of device locale
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}
