package com.fabio.cashcontrol.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

private val LIMIT = longPreferencesKey("monthly_limit_cents")
private val ENABLED_APPS = stringSetPreferencesKey("enabled_apps")
private val SEEN_APPS = stringSetPreferencesKey("seen_apps")
private val HIDE_VALUES = booleanPreferencesKey("hide_values")

/**
 * Preferências simples.
 * enabledApps: apps extras que o usuário mandou ler.
 * seenApps: apps desconhecidos que mandaram algo parecido com movimentação.
 */
data class Prefs(
    val limitCents: Long? = null,
    val enabledApps: Set<String> = emptySet(),
    val seenApps: Set<String> = emptySet(),
    val hideValues: Boolean = false
)

class Settings(private val context: Context) {

    val prefs = context.dataStore.data.map {
        Prefs(it[LIMIT], it[ENABLED_APPS].orEmpty(), it[SEEN_APPS].orEmpty(), it[HIDE_VALUES] ?: false)
    }

    suspend fun isEnabled(app: String) = app in prefs.first().enabledApps

    suspend fun setLimit(cents: Long?) {
        context.dataStore.edit { if (cents == null) it.remove(LIMIT) else it[LIMIT] = cents }
    }

    suspend fun markSeen(app: String) {
        context.dataStore.edit { it[SEEN_APPS] = it[SEEN_APPS].orEmpty() + app }
    }

    suspend fun setEnabled(app: String, enabled: Boolean) {
        context.dataStore.edit {
            val current = it[ENABLED_APPS].orEmpty()
            it[ENABLED_APPS] = if (enabled) current + app else current - app
        }
    }

    suspend fun toggleHideValues() {
        context.dataStore.edit { it[HIDE_VALUES] = !(it[HIDE_VALUES] ?: false) }
    }
}
