package dev.mat.shieldlauncher.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.mat.shieldlauncher.apps.AppCatalog
import dev.mat.shieldlauncher.apps.AppRowModel
import dev.mat.shieldlauncher.apps.AppRowPrefs
import dev.mat.shieldlauncher.apps.AppRowStore
import dev.mat.shieldlauncher.apps.InstalledApp
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    val catalog = AppCatalog(app)
    private val rowStore = AppRowStore(app)

    val installed: StateFlow<List<InstalledApp>> =
        catalog.changes().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val apps: StateFlow<List<InstalledApp>> =
        combine(rowStore.prefs, installed) { prefs, inst -> AppRowModel.visibleRow(prefs, inst) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private fun editRow(change: (AppRowPrefs) -> AppRowPrefs) = viewModelScope.launch {
        rowStore.save(change(rowStore.prefs.first() ?: AppRowModel.defaults()))
    }

    fun moveApp(pkg: String, delta: Int) = editRow { AppRowModel.move(it, pkg, delta) }
    fun hideApp(pkg: String) = editRow { AppRowModel.hide(it, pkg) }
    fun addApp(pkg: String) = editRow { AppRowModel.add(it, pkg) }
}
