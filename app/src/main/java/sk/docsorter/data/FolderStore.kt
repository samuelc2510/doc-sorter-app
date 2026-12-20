package sk.docsorter.data

import android.content.Context
import android.net.Uri

/** Pamätá si koreňový priečinok vybraný cez Storage Access Framework. */
class FolderStore(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("folders", Context.MODE_PRIVATE)

    var rootUri: Uri?
        get() = prefs.getString("root", null)?.let(Uri::parse)
        set(value) = prefs.edit().putString("root", value?.toString()).apply()

    var deleteOriginal: Boolean
        get() = prefs.getBoolean("delete_original", true)
        set(value) = prefs.edit().putBoolean("delete_original", value).apply()

    var onboardingDone: Boolean
        get() = prefs.getBoolean("onboarding_done", false)
        set(value) = prefs.edit().putBoolean("onboarding_done", value).apply()

    fun hasPermission(uri: Uri): Boolean =
        ctx.contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isReadPermission && it.isWritePermission
        }
}
