package dev.mat.shieldlauncher.apps

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dev.mat.shieldlauncher.data.launcherPrefs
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

    private val lastKey = stringPreferencesKey("last_app")

    /** The last app opened from the launcher, or null before the first. */
    val lastApp: Flow<String?> = context.launcherPrefs.data.catch { emit(emptyPreferences()) }.map { it[lastKey] }

    private val openedKey = stringPreferencesKey("opened_at")

    /** When each app was last opened from the launcher (epoch ms). */
    val openedAt: Flow<Map<String, Long>> = context.launcherPrefs.data.catch { emit(emptyPreferences()) }
        .map { OpenedAt.decode(it[openedKey]) }

    suspend fun setLastApp(pkg: String, at: Long) {
        context.launcherPrefs.edit {
            it[lastKey] = pkg
            it[openedKey] = OpenedAt.encode(OpenedAt.decode(it[openedKey]) + (pkg to at))
        }
    }

    suspend fun save(prefs: AppRowPrefs) {
        context.launcherPrefs.edit {
            it[picksKey] = prefs.picks.joinToString("\n")
            it[hiddenKey] = prefs.hidden
        }
    }
}
