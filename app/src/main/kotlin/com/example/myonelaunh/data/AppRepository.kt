package com.example.myonelaunh.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppInfo(
    val packageName: String,
    val activityName: String,
    val label: String
) {
    val componentName: ComponentName
        get() = ComponentName(packageName, activityName)
}

class AppRepository(private val context: Context) {

    private val launcherApps: LauncherApps
        get() = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps

    private val user: UserHandle
        get() = Process.myUserHandle()

    suspend fun loadApps(): List<AppInfo> = withContext(Dispatchers.IO) {
        launcherApps.getActivityList(null, user)
            .map {
                AppInfo(
                    packageName = it.applicationInfo.packageName,
                    activityName = it.name,
                    label = it.label?.toString() ?: it.name
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    fun launch(app: AppInfo) {
        runCatching {
            launcherApps.startMainActivity(app.componentName, user, null, null)
        }
    }
}