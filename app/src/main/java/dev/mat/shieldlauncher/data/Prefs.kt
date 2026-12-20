package dev.mat.shieldlauncher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

/** The launcher's one on-device settings store. */
val Context.launcherPrefs: DataStore<Preferences> by preferencesDataStore(name = "launcher")
