package sk.docsorter.data

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request

data class UpdateInfo(val version: String, val notes: String, val apkUrl: String, val pageUrl: String)

@Serializable
private data class GhAsset(
    val name: String,
    @SerialName("browser_download_url") val url: String,
)

@Serializable
private data class GhRelease(
    @SerialName("tag_name") val tag: String,
    val name: String? = null,
    val body: String? = null,
    @SerialName("html_url") val page: String = "",
    val assets: List<GhAsset> = emptyList(),
)

/** Aktualizácie z GitHub Releases (repozitár musí byť verejný). */
class Updater(private val ctx: Context, private val client: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }

    fun currentVersion(): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "0"
    } catch (e: Exception) {
        "0"
    }

    /** Najnovšie vydanie s APK, alebo null (žiadne vydanie / súkromný repozitár). Pri sieťovej chybe vyhodí výnimku. */
    fun fetchLatest(): UpdateInfo? {
        val req = Request.Builder().url(API_URL).header("Accept", "application/vnd.github+json").build()
        client.newCall(req).execute().use { resp ->
            if (resp.code == 404) return null
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val body = resp.body?.string() ?: return null
            val rel = json.decodeFromString(GhRelease.serializer(), body)
            val apk = rel.assets.firstOrNull { it.name.endsWith(".apk") && isTrustedHttpsUrl(it.url) } ?: return null
            val notes = (rel.body ?: "").lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: ""
            return UpdateInfo(rel.tag.removePrefix("v"), notes, apk.url, rel.page)
        }
    }

    /** Spustí sťahovanie; po dokončení sa otvorí inštalátor. Vráti správu pre používateľa. */
    fun startDownload(info: UpdateInfo): String {
        if (!isTrustedHttpsUrl(info.apkUrl)) return "Nepovolený URL zdroj aktualizácie"
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return "Povoľ tejto aplikácii inštaláciu a potom ťukni na Aktualizovať znova."
        }
        val dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return "Úložisko nie je dostupné"
        val file = File(dir, "triedic-dokumentov-${info.version}.apk")
        file.delete()

        val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val id = dm.enqueue(
            DownloadManager.Request(Uri.parse(info.apkUrl))
                .setTitle("Triedič dokumentov ${info.version}")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(ctx, Environment.DIRECTORY_DOWNLOADS, file.name),
        )
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                if (intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) != id) return
                runCatching { ctx.unregisterReceiver(this) }
                val ok = dm.query(DownloadManager.Query().setFilterById(id)).use { cur ->
                    cur.moveToFirst() &&
                        cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL
                }
                if (ok) install(file)
            }
        }
        ContextCompat.registerReceiver(
            ctx, receiver, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        return "Sťahujem aktualizáciu… po stiahnutí sa otvorí inštalácia."
    }

    private fun install(file: File) {
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private fun isTrustedHttpsUrl(raw: String): Boolean {
        val u = raw.toHttpUrlOrNull() ?: return false
        return u.isHttps && (u.host == "github.com" || u.host.endsWith(".github.com") || u.host == "api.github.com")
    }

    companion object {
        const val REPO_URL = "https://github.com/samuelc2510/doc-sorter-app"
        const val API_URL = "https://api.github.com/repos/samuelc2510/doc-sorter-app/releases/latest"
    }
}
