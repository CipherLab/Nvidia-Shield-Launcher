package dev.mat.shieldlauncher.apps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class TileArt(val bitmap: Bitmap, val isBanner: Boolean)

/** A focused row tile's height in pixels on the SHIELD (150 dp, grown 10%, at 2 px per dp). */
private const val TILE_H = 330
/** The background is blurred at 640 px wide, so this much height is plenty. */
private const val HERO_MIN_H = 200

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
            TileArt(bmp, isBanner)
        }.getOrNull()
        art?.let { artCache.put(pkg, it) }
        return art
    }

    /** The app's banner at its own full resolution (up to 1280 px wide), for the background, which keeps only its blur. */
    fun heroArt(pkg: String): Bitmap? {
        return runCatching {
            val d = pm.getApplicationBanner(pkg)
                ?: pm.getLeanbackLaunchIntentForPackage(pkg)?.let { pm.getActivityBanner(it) }
                ?: return null
            val w = d.intrinsicWidth.takeIf { it > 0 } ?: 320
            val h = d.intrinsicHeight.takeIf { it > 0 } ?: 180
            val scale = minOf(1f, 1280f / w)
            d.toBitmap((w * scale).toInt(), (h * scale).toInt())
        }.getOrNull()
    }

    private val noCustom = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private val ownTiles = android.util.LruCache<String, Bitmap>(24)

    /** The owner's own background art for an app (`assets/art/<package>.jpg`), if any. Off the main thread. */
    fun customHero(pkg: String): Bitmap? = customArt(pkg, HERO_MIN_H)

    /** Own art for the tall capsule (`<package>.capsule.jpg`, 2:3), if any. */
    fun customCapsule(pkg: String): Bitmap? = ownTile("$pkg.capsule")

    /** Own art for the wide first tile (`<package>.wide.jpg`, about 2:1), if any. */
    fun customWide(pkg: String): Bitmap? = ownTile("$pkg.wide")

    private fun ownTile(name: String): Bitmap? = ownTiles.get(name) ?: customArt(name, TILE_H)?.let { b ->
        // Exactly as tall as the biggest it's drawn (a focused tile), not the file's own size.
        val fitted = if (b.height > TILE_H) Bitmap.createScaledBitmap(b, b.width * TILE_H / b.height, TILE_H, true) else b
        fitted.also { ownTiles.put(name, it) }
    }

    /** `assets/art/<name>.jpg` (or .png, .webp), decoded no larger than needed to be [minH] px tall. */
    private fun customArt(name: String, minH: Int): Bitmap? {
        if (name in noCustom) return null
        val bmp = listOf("jpg", "jpeg", "png", "webp").firstNotNullOfOrNull { ext ->
            runCatching {
                val file = "art/$name.$ext"
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.assets.open(file).use { BitmapFactory.decodeStream(it, null, opts) }
                var sample = 1
                while (opts.outHeight / (sample * 2) >= minH) sample *= 2
                context.assets.open(file).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
            }.getOrNull()
        }
        if (bmp == null) noCustom += name
        return bmp
    }

    fun clearArt() { artCache.evictAll(); ownTiles.evictAll(); noCustom.clear() }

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
