package dev.mat.shieldlauncher.apps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class TileArt(val bitmap: Bitmap, val isBanner: Boolean, val accent: Int)

/** Installed apps with a TV launch screen, from PackageManager. */
class AppCatalog(private val context: Context) {
    private val pm = context.packageManager

    fun installed(): List<InstalledApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .map { InstalledApp(it.packageName, it.loadLabel(pm).toString()) }
            .sortedBy { it.label.lowercase() }
    }

    private val artCache = android.util.LruCache<String, TileArt>(48)

    /** Banner if the app has one, otherwise its icon. Call off the main thread. */
    fun tileArt(pkg: String): TileArt? {
        artCache.get(pkg)?.let { return it }
        val art = runCatching {
            val banner = pm.getApplicationBanner(pkg)
                ?: pm.getLeanbackLaunchIntentForPackage(pkg)?.let { pm.getActivityBanner(it) }
            val (bmp, isBanner) = if (banner != null) banner.toBitmap(576, 324) to true
            else pm.getApplicationIcon(pkg).toBitmap(128, 128) to false
            TileArt(bmp, isBanner, accentOf(bmp))
        }.getOrNull()
        art?.let { artCache.put(pkg, it) }
        return art
    }

    private val heroCache = android.util.LruCache<String, Bitmap>(32)

    /** The app's banner at its own full resolution (up to 1280 px wide), for the big background. */
    fun heroArt(pkg: String): Bitmap? {
        heroCache.get(pkg)?.let { return it }
        val bmp = runCatching {
            val d = pm.getApplicationBanner(pkg)
                ?: pm.getLeanbackLaunchIntentForPackage(pkg)?.let { pm.getActivityBanner(it) }
                ?: return null
            val w = d.intrinsicWidth.takeIf { it > 0 } ?: 320
            val h = d.intrinsicHeight.takeIf { it > 0 } ?: 180
            val scale = minOf(1f, 1280f / w)
            d.toBitmap((w * scale).toInt(), (h * scale).toInt())
        }.getOrNull()
        bmp?.let { heroCache.put(pkg, it) }
        return bmp
    }

    private val noCustom = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    /** The owner's own background art for an app (`assets/art/<package>.jpg`), if any. Off the main thread. */
    fun customHero(pkg: String): Bitmap? = customArt(pkg, null)

    /** Own art for the tall capsule (`<package>.capsule.jpg`, 2:3), if any. */
    fun customCapsule(pkg: String): Bitmap? = customArt(pkg, "capsule")

    /** Own art for the wide first tile (`<package>.wide.jpg`, about 2:1), if any. */
    fun customWide(pkg: String): Bitmap? = customArt(pkg, "wide")

    /** `assets/art/<package>[.<kind>].jpg` (or .png, .webp), up to 1920 px wide. */
    private fun customArt(pkg: String, kind: String?): Bitmap? {
        val name = if (kind == null) pkg else "$pkg.$kind"
        if (name in noCustom) return null
        heroCache.get("custom:$name")?.let { return it }
        val bmp = listOf("jpg", "jpeg", "png", "webp").firstNotNullOfOrNull { ext ->
            runCatching { context.assets.open("art/$name.$ext").use { android.graphics.BitmapFactory.decodeStream(it) } }.getOrNull()
        }?.let { b -> if (b.width > 1920) Bitmap.createScaledBitmap(b, 1920, b.height * 1920 / b.width, true) else b }
        if (bmp == null) noCustom += name else heroCache.put("custom:$name", bmp)
        return bmp
    }

    fun clearArt() { artCache.evictAll(); heroCache.evictAll(); noCustom.clear() }

    private fun accentOf(b: Bitmap): Int {
        val small = Bitmap.createScaledBitmap(b, 48, 27, true)
        val px = IntArray(48 * 27).also { small.getPixels(it, 0, 48, 0, 0, 48, 27) }
        return dev.mat.shieldlauncher.ui.Accent.of(px)
    }

    /** Told the package of every app this launcher opens, so home can come back to it. */
    var onLaunched: (String) -> Unit = {}

    fun launch(pkg: String): Boolean {
        val intent = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg) ?: return false
        val ok = runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
        if (ok) onLaunched(pkg)
        return ok
    }

    /** Opens a link an app published (Watch next), only ever in that app. False if it can't. */
    fun openLink(pkg: String, link: String): Boolean {
        val ok = runCatching {
            val i = Intent.parseUri(link, if (link.startsWith("intent:")) Intent.URI_INTENT_SCHEME else 0)
            i.component = null
            i.selector = null
            i.setPackage(pkg)
            i.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            context.startActivity(i)
        }.isSuccess
        if (ok) onLaunched(pkg)
        return ok
    }

    /** Emits the installed list now and whenever a package is added, removed or changed. */
    fun changes(): Flow<List<InstalledApp>> = callbackFlow {
        trySend(installed())
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) { clearArt(); trySend(installed()) }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        context.registerReceiver(receiver, filter)
        awaitClose { context.unregisterReceiver(receiver) }
    }
}
