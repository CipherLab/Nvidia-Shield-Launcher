package dev.mat.shieldlauncher.history

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.security.MessageDigest

/** Watch history kept on the Shield only: a JSON file plus saved artwork. */
class HistoryStore(context: Context, private val scope: CoroutineScope) {
    private val file = File(context.filesDir, "watch_history.json")
    val artDir = File(context.filesDir, "history_art").apply { mkdirs() }
    private val lock = Mutex()
    private val _items = MutableStateFlow<List<WatchEntry>>(emptyList())
    val items: StateFlow<List<WatchEntry>> = _items

    init {
        scope.launch(Dispatchers.IO) {
            lock.withLock { _items.value = if (file.exists()) WatchHistory.fromJson(file.readText()) else emptyList() }
        }
    }

    fun record(entry: WatchEntry, art: Bitmap?) = scope.launch(Dispatchers.IO) {
        lock.withLock {
            // Save artwork once per item; later snapshots reuse it.
            val name = _items.value.firstOrNull { it.packageName == entry.packageName && it.title == entry.title }?.artFile
                ?: art?.let { saveArt(entry, it) }
            update(WatchHistory.record(_items.value, entry.copy(artFile = name)))
        }
    }

    fun remove(entry: WatchEntry) = scope.launch(Dispatchers.IO) {
        lock.withLock { update(WatchHistory.remove(_items.value, entry.packageName, entry.title)) }
    }

    private fun update(list: List<WatchEntry>) {
        _items.value = list
        val tmp = File(file.path + ".tmp")
        tmp.writeText(WatchHistory.toJson(list))
        tmp.renameTo(file)
        // Delete artwork nothing refers to any more.
        val used = list.mapNotNull { it.artFile }.toSet()
        artDir.listFiles()?.filter { it.name !in used }?.forEach { it.delete() }
    }

    private fun saveArt(entry: WatchEntry, art: Bitmap): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-1").digest("${entry.packageName}/${entry.title}".toByteArray())
        val name = digest.joinToString("") { "%02x".format(it) }.take(16) + ".jpg"
        File(artDir, name).outputStream().use { art.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        name
    }.getOrNull()
}
