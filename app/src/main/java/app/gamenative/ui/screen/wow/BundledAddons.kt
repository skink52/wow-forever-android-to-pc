package app.gamenative.ui.screen.wow

import android.content.Context
import app.gamenative.utils.Net
import java.io.File
import java.io.IOException
import okhttp3.Request
import org.json.JSONObject
import timber.log.Timber

/** Add-ons the PC fork installs and keeps current on every launch. A failure never stops the game from starting. */
internal object BundledAddons {
    private const val BAR_SCALE = "WoWForeverPC"
    private const val QUESTIE_RELEASES = "https://api.github.com/repos/Questie/Questie/releases/latest"
    private const val QUESTIE_MARKER = ".wowforever-release"

    fun install(context: Context, gameRoot: File, onStatus: (String) -> Unit) {
        val addonsDir = File(gameRoot, "${WowClientDownloader.FLAVOR_DIR}/Interface/AddOns")
        runCatching { installBarScale(context, addonsDir, interfaceVersion(gameRoot)) }
            .onFailure { Timber.w(it, "Couldn't install $BAR_SCALE") }
        runCatching { updateQuestie(addonsDir, onStatus) }
            .onFailure { Timber.w(it, "Couldn't install or update Questie") }
    }

    /** The .toc Interface number of the installed client, e.g. 1.15.8 -> 11508, so the add-on isn't "out of date". */
    internal fun interfaceVersion(gameRoot: File): String? {
        val version = WowClientDownloader.readBuildInfo(File(gameRoot, WowClientDownloader.BUILD_INFO))?.get("Version")
        val (major, minor, patch) = version?.split('.')?.take(3)?.mapNotNull { it.toIntOrNull() }
            ?.takeIf { it.size == 3 } ?: return null
        return (major * 10000 + minor * 100 + patch).toString()
    }

    private fun installBarScale(context: Context, addonsDir: File, interfaceVersion: String?) {
        val dir = File(addonsDir, BAR_SCALE).apply { mkdirs() }
        context.assets.open("addons/$BAR_SCALE/$BAR_SCALE.lua").use { input ->
            File(dir, "$BAR_SCALE.lua").outputStream().use { input.copyTo(it) }
        }
        File(dir, "$BAR_SCALE.toc").writeText(
            listOfNotNull(
                interfaceVersion?.let { "## Interface: $it" },
                "## Title: WoW Forever PC",
                "## Notes: Scales the main action bar on a PC screen. /barscale 0.6",
                "## SavedVariables: WoWForeverPCDB",
                "$BAR_SCALE.lua",
            ).joinToString("\n") + "\n",
        )
    }

    /** Installs Questie from its latest GitHub release (it ships a Questie_Forever.toc), and again whenever a newer one is out. */
    private fun updateQuestie(addonsDir: File, onStatus: (String) -> Unit) {
        val release = get(QUESTIE_RELEASES) { JSONObject(it.string()) }
        val tag = release.getString("tag_name")
        val marker = File(addonsDir, "Questie/$QUESTIE_MARKER")
        if (marker.isFile && marker.readText().trim() == tag) return

        val assets = release.getJSONArray("assets")
        val url = (0 until assets.length()).map { assets.getJSONObject(it) }
            .firstOrNull { it.getString("name").endsWith(".zip", ignoreCase = true) }
            ?.getString("browser_download_url") ?: throw IOException("Questie $tag has no .zip")
        onStatus("Installing Questie $tag...")
        val zip = File(addonsDir.parentFile, "questie-download.zip")
        try {
            get(url) { body -> zip.outputStream().use { body.byteStream().copyTo(it) } }
            AddonImporter.install(zip, addonsDir)
            marker.writeText(tag)
        } finally {
            zip.delete()
        }
    }

    private fun <T> get(url: String, read: (okhttp3.ResponseBody) -> T): T {
        val request = Request.Builder().url(url).header("User-Agent", "WoW-Forever-Android")
            .header("Accept", if (url.startsWith("https://api.github.com")) "application/vnd.github+json" else "*/*").build()
        Net.http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} for $url")
            return read(response.body ?: throw IOException("Empty response from $url"))
        }
    }
}
