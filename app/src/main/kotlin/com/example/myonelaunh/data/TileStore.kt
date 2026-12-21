package com.example.myonelaunh.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class TileSize { S1x1, S2x1, S2x2, S4x1, S4x2 }

enum class TileType {
    CLOCK, APP, RAM, BATTERY, STORAGE, NETWORK, CPU,
    WIDGET, FOLDER, WEATHER, MEDIA
}

data class TileItem(
    val id: String,
    val type: TileType,
    val size: TileSize,
    val packageName: String = "",
    val activityName: String = "",
    val label: String = "",
    val appWidgetId: Int = -1,
    val folderItems: List<AppInfo> = emptyList()
)

object TileStore {

    private const val PREFS = "launcher_tiles"
    private const val KEY_TILES = "tiles_json"

    fun loadTiles(context: Context): List<TileItem>? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_TILES, null) ?: return null
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<TileItem>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val folderArr = o.optJSONArray("folder")
                val folderItems = mutableListOf<AppInfo>()
                if (folderArr != null) {
                    for (j in 0 until folderArr.length()) {
                        val fo = folderArr.getJSONObject(j)
                        folderItems.add(
                            AppInfo(
                                packageName = fo.optString("pkg"),
                                activityName = fo.optString("act"),
                                label = fo.optString("label")
                            )
                        )
                    }
                }
                list.add(
                    TileItem(
                        id = o.getString("id"),
                        type = TileType.valueOf(o.getString("type")),
                        size = TileSize.valueOf(o.getString("size")),
                        packageName = o.optString("pkg"),
                        activityName = o.optString("act"),
                        label = o.optString("label"),
                        appWidgetId = o.optInt("widgetId", -1),
                        folderItems = folderItems
                    )
                )
            }
            list
        }.getOrNull()
    }

    fun saveTiles(context: Context, tiles: List<TileItem>) {
        val arr = JSONArray()
        tiles.forEach { t ->
            val o = JSONObject()
            o.put("id", t.id)
            o.put("type", t.type.name)
            o.put("size", t.size.name)
            o.put("pkg", t.packageName)
            o.put("act", t.activityName)
            o.put("label", t.label)
            o.put("widgetId", t.appWidgetId)
            if (t.folderItems.isNotEmpty()) {
                val fArr = JSONArray()
                t.folderItems.forEach { a ->
                    val fo = JSONObject()
                    fo.put("pkg", a.packageName)
                    fo.put("act", a.activityName)
                    fo.put("label", a.label)
                    fArr.put(fo)
                }
                o.put("folder", fArr)
            }
            arr.put(o)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TILES, arr.toString())
            .apply()
    }

    fun appTileId(app: AppInfo): String = "app:${app.packageName}/${app.activityName}"

    fun upsertAppTile(
        context: Context,
        current: List<TileItem>,
        app: AppInfo,
        size: TileSize
    ): List<TileItem> {
        val id = appTileId(app)
        val newTile = TileItem(
            id = id,
            type = TileType.APP,
            size = size,
            packageName = app.packageName,
            activityName = app.activityName,
            label = app.label
        )
        val idx = current.indexOfFirst { it.id == id }
        val updated = if (idx >= 0) {
            current.toMutableList().also { it[idx] = newTile }
        } else {
            current + newTile
        }
        saveTiles(context, updated)
        return updated
    }

    fun addWidgetTile(
        context: Context,
        current: List<TileItem>,
        appWidgetId: Int,
        label: String,
        size: TileSize = TileSize.S2x2
    ): List<TileItem> {
        val id = "widget:$appWidgetId"
        if (current.any { it.id == id }) return current
        val tile = TileItem(
            id = id,
            type = TileType.WIDGET,
            size = size,
            label = label,
            appWidgetId = appWidgetId
        )
        val updated = current + tile
        saveTiles(context, updated)
        return updated
    }

    fun createFolder(
        context: Context,
        current: List<TileItem>,
        name: String,
        initialApps: List<AppInfo>
    ): List<TileItem> {
        val id = "folder:${System.currentTimeMillis()}"
        val tile = TileItem(
            id = id,
            type = TileType.FOLDER,
            size = TileSize.S2x2,
            label = name.ifBlank { "Папка" },
            folderItems = initialApps
        )
        val updated = current + tile
        saveTiles(context, updated)
        return updated
    }

    fun addAppToFolder(
        context: Context,
        current: List<TileItem>,
        folderId: String,
        app: AppInfo
    ): List<TileItem> {
        val updated = current.map { t ->
            if (t.id == folderId && t.type == TileType.FOLDER) {
                val exists = t.folderItems.any {
                    it.packageName == app.packageName && it.activityName == app.activityName
                }
                if (exists) t else t.copy(folderItems = t.folderItems + app)
            } else t
        }
        saveTiles(context, updated)
        return updated
    }

    fun removeAppFromFolder(
        context: Context,
        current: List<TileItem>,
        folderId: String,
        app: AppInfo
    ): List<TileItem> {
        val updated = current.map { t ->
            if (t.id == folderId && t.type == TileType.FOLDER) {
                t.copy(folderItems = t.folderItems.filterNot {
                    it.packageName == app.packageName && it.activityName == app.activityName
                })
            } else t
        }
        saveTiles(context, updated)
        return updated
    }

    fun renameFolder(
        context: Context,
        current: List<TileItem>,
        folderId: String,
        newName: String
    ): List<TileItem> {
        val updated = current.map { t ->
            if (t.id == folderId && t.type == TileType.FOLDER) {
                t.copy(label = newName.ifBlank { "Папка" })
            } else t
        }
        saveTiles(context, updated)
        return updated
    }

    fun updateTileSize(
        context: Context,
        current: List<TileItem>,
        id: String,
        size: TileSize
    ): List<TileItem> {
        val updated = current.map {
            if (it.id == id) it.copy(size = size) else it
        }
        saveTiles(context, updated)
        return updated
    }

    fun removeTile(
        context: Context,
        current: List<TileItem>,
        id: String
    ): List<TileItem> {
        val updated = current.filterNot { it.id == id }
        saveTiles(context, updated)
        return updated
    }

    fun moveTileById(
        context: Context,
        current: List<TileItem>,
        fromId: String,
        toId: String
    ): List<TileItem> {
        val fromIdx = current.indexOfFirst { it.id == fromId }
        val toIdx = current.indexOfFirst { it.id == toId }
        if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) return current
        val mutable = current.toMutableList()
        val item = mutable.removeAt(fromIdx)
        mutable.add(toIdx, item)
        saveTiles(context, mutable)
        return mutable
    }

    fun ensureSystemTiles(current: List<TileItem>): List<TileItem> {
        val existing = current.map { it.type }.toSet()
        val missing = mutableListOf<TileItem>()
        if (TileType.WEATHER !in existing)
            missing.add(TileItem(id = "sys_weather", type = TileType.WEATHER, size = TileSize.S2x2, label = "Погода"))
        if (TileType.MEDIA !in existing)
            missing.add(TileItem(id = "sys_media", type = TileType.MEDIA, size = TileSize.S2x1, label = "Медиа"))
        if (TileType.BATTERY !in existing)
            missing.add(TileItem(id = "sys_battery", type = TileType.BATTERY, size = TileSize.S2x1, label = "Батарея"))
        if (TileType.RAM !in existing)
            missing.add(TileItem(id = "sys_ram", type = TileType.RAM, size = TileSize.S1x1, label = "RAM"))
        if (TileType.STORAGE !in existing)
            missing.add(TileItem(id = "sys_storage", type = TileType.STORAGE, size = TileSize.S1x1, label = "Память"))
        if (TileType.NETWORK !in existing)
            missing.add(TileItem(id = "sys_network", type = TileType.NETWORK, size = TileSize.S2x1, label = "Сеть"))
        if (TileType.CPU !in existing)
            missing.add(TileItem(id = "sys_cpu", type = TileType.CPU, size = TileSize.S2x1, label = "CPU"))
        return current + missing
    }
}