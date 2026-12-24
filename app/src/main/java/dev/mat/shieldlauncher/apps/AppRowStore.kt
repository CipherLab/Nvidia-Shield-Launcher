package dev.mat.shieldlauncher.apps

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dev.mat.shieldlauncher.data.launcherPrefs
import dev.mat.shieldlauncher.history.WatchHistory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import androidx.datastore.preferences.core.emptyPreferences

class AppRowStore(private val context: Context) {
    private val picksKey = stringPreferencesKey("row_picks")
    private val hiddenKey = stringSetPreferencesKey("row_hidden")

    /** null until the owner has changed the row (first run uses the defaults). */
    val prefs: Flow<AppRowPrefs?> = context.launcherPrefs.data.catch { emit(emptyPreferences()) }.map { p ->
        p[picksKey]?.let { AppRowPrefs(it.split('\n').filter(String::isNotBlank), p[hiddenKey] ?: emptySet()) }
    }

    private val openedKey = stringPreferencesKey("opened_at")

    /** When each app was last opened from the launcher (epoch ms). */
    val openedAt: Flow<Map<String, Long>> = context.launcherPrefs.data.catch { emit(emptyPreferences()) }
        .map { OpenedAt.decode(it[openedKey]) }

    suspend fun setOpened(pkg: String, at: Long) {
        context.launcherPrefs.edit {
            it[openedKey] = OpenedAt.encode(OpenedAt.decode(it[openedKey]) + (pkg to at))
        }
    }

    private val addedKey = stringPreferencesKey("added_at")

    /** When apps were added to the row by hand: counts as recent, so a new one isn't cut off by the limit. */
    val addedAt: Flow<Map<String, Long>> = context.launcherPrefs.data.catch { emit(emptyPreferences()) }
        .map { OpenedAt.decode(it[addedKey]) }

    suspend fun setAdded(pkg: String, at: Long) {
        context.launcherPrefs.edit { it[addedKey] = OpenedAt.encode(OpenedAt.decode(it[addedKey]) + (pkg to at)) }
    }

    private val manualKey = stringPreferencesKey("manual_order")

    val manualOrder: Flow<ManualOrder?> = context.launcherPrefs.data.catch { emit(emptyPreferences()) }
        .map { ManualOrder.decode(it[manualKey]) }

    suspend fun setManualOrder(order: ManualOrder) { context.launcherPrefs.edit { it[manualKey] = order.encode() } }

    private val removedKey = stringPreferencesKey("continue_removed")

    /** Shows removed from the Continue card, and when. */
    val continueRemoved: Flow<Map<String, Long>> = context.launcherPrefs.data.catch { emit(emptyPreferences()) }
        .map { OpenedAt.decode(it[removedKey]) }

    suspend fun setContinueRemoved(key: String, at: Long) {
        context.launcherPrefs.edit { p ->
            // Cards look back no further than this, so older removals no longer matter.
            val recent = OpenedAt.decode(p[removedKey]).filterValues { at - it <= WatchHistory.MAX_AGE_MS }
            p[removedKey] = OpenedAt.encode(recent + (key to at))
        }
    }

    suspend fun save(prefs: AppRowPrefs) {
        context.launcherPrefs.edit {
            it[picksKey] = prefs.picks.joinToString("\n")
            it[hiddenKey] = prefs.hidden
        }
    }
}
