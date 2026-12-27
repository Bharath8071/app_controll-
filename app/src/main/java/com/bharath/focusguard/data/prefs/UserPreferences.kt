package com.bharath.focusguard.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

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

object LocalChecklistCodec {
    fun parse(raw: String): List<LocalChecklistItem> {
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

    fun serialize(items: List<LocalChecklistItem>): String {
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
}

private val Context.dataStore by preferencesDataStore(name = "focusguard_prefs")

class UserPreferences(private val context: Context) {
    val notionToken: Flow<String> = context.dataStore.data.map { it[TOKEN] ?: "" }
    val notionDatabaseId: Flow<String> = context.dataStore.data.map { it[DATABASE_ID] ?: "" }

    /**
     * Whether the app controller (blocking) is currently enabled.
     * Defaults to true (always on). When disabled manually, it stores the date the user
     * disabled it so the service can auto-re-enable it at midnight.
     */
    val controllerEnabled: Flow<Boolean> = context.dataStore.data.map { it[CONTROLLER_ENABLED] ?: true }

    /**
     * The yyyy-MM-dd date string on which the controller was disabled.
     * Used by the service to detect a day rollover and auto-re-enable the controller.
     * Empty string means the controller has never been manually disabled.
     */
    val disabledUntilDate: Flow<String> = context.dataStore.data.map { it[DISABLED_UNTIL_DATE] ?: "" }

    suspend fun getToken(): String = context.dataStore.data.first()[TOKEN] ?: ""
    suspend fun getDatabaseId(): String = context.dataStore.data.first()[DATABASE_ID] ?: ""

    /** Phase 9: resumable onboarding step (0..8). */
    val onboardingStep: Flow<Int> = context.dataStore.data.map { it[ONBOARDING_STEP] ?: 0 }
    suspend fun setOnboardingStep(step: Int) {
        context.dataStore.edit { prefs -> prefs[ONBOARDING_STEP] = step }
    }

    suspend fun setNotionCredentials(token: String, databaseId: String) {
        context.dataStore.edit { prefs ->
            prefs[TOKEN] = token.trim()
            prefs[DATABASE_ID] = databaseId.trim()
        }
    }

    /** Disable the controller until midnight. Records today's date so the service can auto-re-enable at midnight. */
    suspend fun disableController(todayDate: String) {
        context.dataStore.edit { prefs ->
            prefs[CONTROLLER_ENABLED] = false
            prefs[DISABLED_UNTIL_DATE] = todayDate
        }
    }

    /** Enable (or re-enable) the controller and clear the disabled-until date. */
    suspend fun enableController() {
        context.dataStore.edit { prefs ->
            prefs[CONTROLLER_ENABLED] = true
            prefs[DISABLED_UNTIL_DATE] = ""
        }
    }

    /**
     * Persisted Home theme preference for the Verdiqt design:
     * false = White Studio (light, default), true = Dark Grid.
     */
    val katonDarkTheme: Flow<Boolean> = context.dataStore.data.map { it[KATON_DARK_THEME] ?: false }

    suspend fun setKatonDarkTheme(dark: Boolean) {
        setDarkThemeSync(context, dark)
        context.dataStore.edit { prefs -> prefs[KATON_DARK_THEME] = dark }
    }

    /** Selected source on the Notes/Checklist tab: "local" or "notion". */
    val checklistSource: Flow<String> = context.dataStore.data.map { it[CHECKLIST_SOURCE] ?: "local" }

    suspend fun getChecklistSource(): String =
        context.dataStore.data.first()[CHECKLIST_SOURCE] ?: "local"

    suspend fun setChecklistSource(source: String) {
        context.dataStore.edit { prefs -> prefs[CHECKLIST_SOURCE] = source }
    }

    /** JSON-serialized local nested checklist items (ordered high-to-low priority). */
    val localChecklistJson: Flow<String> = context.dataStore.data.map { it[LOCAL_CHECKLIST_JSON] ?: "" }

    suspend fun setLocalChecklistJson(json: String) {
        context.dataStore.edit { prefs -> prefs[LOCAL_CHECKLIST_JSON] = json }
    }

    /**
     * Returns the top 3 highest-priority local checklist items for the "Before you open" gate.
     * Unchecked items are prioritized first in their High -> Low list order.
     */
    suspend fun getTopLocalGateTasks(): List<com.bharath.focusguard.data.local.entities.NotionTask> {
        val items = LocalChecklistCodec.parse(localChecklistJson.first())
        val ordered = items.sortedBy { it.done }
        return ordered.take(3).mapIndexed { idx, item ->
            com.bharath.focusguard.data.local.entities.NotionTask(
                notionPageId = item.id,
                title = item.text,
                isChecked = item.done,
                lastSyncedAt = 0L,
                priorityRank = idx + 1,
            )
        }
    }

    suspend fun setLocalTaskChecked(id: String, checked: Boolean) {
        val current = LocalChecklistCodec.parse(localChecklistJson.first())
        val updated = current.map { item ->
            if (item.id == id) item.copy(done = checked) else item
        }
        setLocalChecklistJson(LocalChecklistCodec.serialize(updated))
    }

    /** Global default max daily usable time (minutes) per app; defaults to 30m. */
    val defaultDailyBudgetMinutes: Flow<Int> =
        context.dataStore.data.map { it[DEFAULT_DAILY_BUDGET_MINUTES] ?: 30 }

    suspend fun getDefaultDailyBudgetMinutes(): Int =
        context.dataStore.data.first()[DEFAULT_DAILY_BUDGET_MINUTES] ?: 30

    suspend fun setDefaultDailyBudgetMinutes(minutes: Int) {
        context.dataStore.edit { prefs -> prefs[DEFAULT_DAILY_BUDGET_MINUTES] = minutes.coerceIn(1, 1440) }
    }

    /** Tracks the last yyyy-MM-dd date on which per-app budgets were reset to default. */
    suspend fun getLastBudgetResetDate(): String =
        context.dataStore.data.first()[LAST_BUDGET_RESET_DATE] ?: ""

    suspend fun setLastBudgetResetDate(date: String) {
        context.dataStore.edit { prefs -> prefs[LAST_BUDGET_RESET_DATE] = date }
    }

    companion object {
        private val TOKEN = stringPreferencesKey("notion_token")
        private val DATABASE_ID = stringPreferencesKey("notion_database_id")
        private val CONTROLLER_ENABLED = booleanPreferencesKey("controller_enabled")
        private val DISABLED_UNTIL_DATE = stringPreferencesKey("disabled_until_date")
        private val ONBOARDING_STEP = intPreferencesKey("onboarding_step")
        private val KATON_DARK_THEME = booleanPreferencesKey("katon_dark_theme")
        private val CHECKLIST_SOURCE = stringPreferencesKey("checklist_source")
        private val LOCAL_CHECKLIST_JSON = stringPreferencesKey("local_checklist_json")
        private val DEFAULT_DAILY_BUDGET_MINUTES = intPreferencesKey("default_daily_budget_minutes")
        private val LAST_BUDGET_RESET_DATE = stringPreferencesKey("last_budget_reset_date")

        private const val SYNC_PREFS = "focusguard_sync_theme"

        fun isDarkThemeSync(context: Context): Boolean =
            context.getSharedPreferences(SYNC_PREFS, Context.MODE_PRIVATE)
                .getBoolean("katon_dark_theme", false)

        fun setDarkThemeSync(context: Context, dark: Boolean) {
            context.getSharedPreferences(SYNC_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("katon_dark_theme", dark)
                .apply()
        }

        fun applyWindowTheme(activity: android.app.Activity, dark: Boolean = isDarkThemeSync(activity)) {
            val bgColor = if (dark) 0xFF060606.toInt() else 0xFFEFEEF3.toInt()
            val window = activity.window
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(bgColor))
            window.statusBarColor = bgColor
            window.navigationBarColor = bgColor
            val controller = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
}
