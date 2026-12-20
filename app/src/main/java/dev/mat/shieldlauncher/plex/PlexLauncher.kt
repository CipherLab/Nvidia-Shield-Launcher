package dev.mat.shieldlauncher.plex

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder

/** Opens a continue-watching item in the Plex app, falling back to just opening Plex. */
class PlexLauncher(private val context: Context) {
    fun open(item: ContinueItem, machineId: String?) {
        val key = URLEncoder.encode("/library/metadata/${item.ratingKey}", "UTF-8")
        val server = machineId?.let { "&server=$it" }.orEmpty()
        val tries = listOf(
            "plex://play/?metadataKey=$key$server",
            "plex://preplay/?metadataKey=$key$server",
        )
        for (uri in tries) {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage(PLEX_APP).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try { context.startActivity(i); return } catch (_: ActivityNotFoundException) {}
        }
        context.packageManager.getLeanbackLaunchIntentForPackage(PLEX_APP)
            ?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    companion object { const val PLEX_APP = "com.plexapp.android" }
}
