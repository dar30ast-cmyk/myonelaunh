package com.example.myonelaunh.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject

data class QuickApp(
    val packageName: String,
    val activityName: String,
    val label: String
)

object QuickAccessStore {

    private const val PREFS = "launcher_quick_access"
    private const val KEY_FAVORITES = "favorites_json"
    private const val KEY_DOCK = "dock_json"
    private const val KEY_DOCK_INIT = "dock_initialized"

    const val MAX_FAVORITES = 15
    const val MAX_DOCK = 5

    fun loadFavorites(context: Context): List<QuickApp> = loadList(context, KEY_FAVORITES)
    fun loadDock(context: Context): List<QuickApp> = loadList(context, KEY_DOCK)

    fun saveFavorites(context: Context, list: List<QuickApp>) = saveList(context, KEY_FAVORITES, list)
    fun saveDock(context: Context, list: List<QuickApp>) = saveList(context, KEY_DOCK, list)

    private fun loadList(context: Context, key: String): List<QuickApp> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val res = mutableListOf<QuickApp>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                res.add(
                    QuickApp(
                        packageName = o.getString("pkg"),
                        activityName = o.getString("act"),
                        label = o.optString("label")
                    )
                )
            }
            res
        }.getOrDefault(emptyList())
    }

    private fun saveList(context: Context, key: String, list: List<QuickApp>) {
        val arr = JSONArray()
        list.forEach { a ->
            val o = JSONObject()
            o.put("pkg", a.packageName)
            o.put("act", a.activityName)
            o.put("label", a.label)
            arr.put(o)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(key, arr.toString())
            .apply()
    }

    fun addFavorite(context: Context, app: AppInfo): List<QuickApp> =
        addFavorite(context, QuickApp(app.packageName, app.activityName, app.label))

    fun addFavorite(context: Context, app: QuickApp): List<QuickApp> {
        val current = loadFavorites(context)
        if (current.any { it.packageName == app.packageName && it.activityName == app.activityName }) return current
        if (current.size >= MAX_FAVORITES) return current
        val updated = current + app
        saveFavorites(context, updated)
        return updated
    }

    fun removeFavorite(context: Context, app: QuickApp): List<QuickApp> {
        val updated = loadFavorites(context).filterNot {
            it.packageName == app.packageName && it.activityName == app.activityName
        }
        saveFavorites(context, updated)
        return updated
    }

    fun moveFavorite(context: Context, from: QuickApp, to: QuickApp): List<QuickApp> {
        val current = loadFavorites(context).toMutableList()
        val fromIdx = current.indexOfFirst {
            it.packageName == from.packageName && it.activityName == from.activityName
        }
        val toIdx = current.indexOfFirst {
            it.packageName == to.packageName && it.activityName == to.activityName
        }
        if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) return current
        val item = current.removeAt(fromIdx)
        current.add(toIdx, item)
        saveFavorites(context, current)
        return current
    }

    fun addDock(context: Context, app: AppInfo): List<QuickApp> =
        addDock(context, QuickApp(app.packageName, app.activityName, app.label))

    fun addDock(context: Context, app: QuickApp): List<QuickApp> {
        val current = loadDock(context)
        if (current.any { it.packageName == app.packageName && it.activityName == app.activityName }) return current
        if (current.size >= MAX_DOCK) return current
        val updated = current + app
        saveDock(context, updated)
        return updated
    }

    fun removeDock(context: Context, app: QuickApp): List<QuickApp> {
        val updated = loadDock(context).filterNot {
            it.packageName == app.packageName && it.activityName == app.activityName
        }
        saveDock(context, updated)
        return updated
    }

    fun moveDock(context: Context, from: QuickApp, to: QuickApp): List<QuickApp> {
        val current = loadDock(context).toMutableList()
        val fromIdx = current.indexOfFirst {
            it.packageName == from.packageName && it.activityName == from.activityName
        }
        val toIdx = current.indexOfFirst {
            it.packageName == to.packageName && it.activityName == to.activityName
        }
        if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) return current
        val item = current.removeAt(fromIdx)
        current.add(toIdx, item)
        saveDock(context, current)
        return current
    }

    fun autoFillDockIfNeeded(context: Context, allApps: List<AppInfo>): List<QuickApp> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val initialized = prefs.getBoolean(KEY_DOCK_INIT, false)
        val existing = loadDock(context)
        if (initialized) return existing

        val pm = context.packageManager
        val result = mutableListOf<QuickApp>()

        fun findApp(pkgs: List<String>, intent: Intent): AppInfo? {
            for (pkg in pkgs) {
                val found = allApps.firstOrNull { it.packageName == pkg }
                if (found != null) return found
            }
            val resolve = runCatching {
                pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }.getOrNull()
            val info = resolve?.activityInfo ?: return null
            return allApps.firstOrNull { it.packageName == info.packageName }
                ?: allApps.firstOrNull { it.packageName == info.packageName && it.activityName == info.name }
        }

        val phone = findApp(
            listOf(
                "com.android.dialer", "com.google.android.dialer",
                "com.samsung.android.dialer", "com.oplus.dialer", "com.coloros.dialer"
            ),
            Intent(Intent.ACTION_DIAL)
        )
        val sms = findApp(
            listOf(
                "com.android.mms", "com.google.android.apps.messaging",
                "com.samsung.android.messaging", "com.oplus.messages", "com.coloros.mms"
            ),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))
        )
        val browser = findApp(
            listOf(
                "com.android.chrome", "com.android.browser", "org.mozilla.firefox",
                "com.sec.android.app.sbrowser", "com.heytap.browser", "com.coloros.browser"
            ),
            Intent(Intent.ACTION_VIEW, Uri.parse("http://example.com"))
        )
        val camera = findApp(
            listOf(
                "com.android.camera", "com.google.android.GoogleCamera",
                "com.samsung.android.camera", "com.oplus.camera", "com.coloros.camera"
            ),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        )

        listOfNotNull(phone, sms, browser, camera)
            .distinctBy { it.packageName + "/" + it.activityName }
            .forEach { result.add(QuickApp(it.packageName, it.activityName, it.label)) }

        if (result.isNotEmpty()) saveDock(context, result)
        prefs.edit().putBoolean(KEY_DOCK_INIT, true).apply()
        return result
    }
}