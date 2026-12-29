package com.driveos.launcher.data.apps

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.driveos.launcher.data.model.AppInfo
import com.driveos.launcher.data.model.LauncherSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale

class InstalledAppsRepository(private val context: Context) {

    private val pm: PackageManager = context.packageManager
    private val collator: Collator = Collator.getInstance(Locale("pt", "BR")).apply {
        strength = Collator.PRIMARY
    }

    fun observeInstalledApps(): Flow<List<AppInfo>> = callbackFlow {
        send(loadApps())

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                launch(Dispatchers.IO) {
                    send(loadApps())
                }
            }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }

        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }.flowOn(Dispatchers.IO)

    fun loadApps(): List<AppInfo> {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        return resolveInfos
            .asSequence()
            .filter { it.activityInfo.packageName != context.packageName }
            .map { info ->
                val component = ComponentName(info.activityInfo.packageName, info.activityInfo.name)
                AppInfo(
                    label = info.loadLabel(pm).toString(),
                    packageName = info.activityInfo.packageName,
                    componentName = component.flattenToString(),
                    icon = runCatching { info.loadIcon(pm) }.getOrNull()
                )
            }
            .distinctBy { it.componentName }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
            .toList()
    }

    fun launchComponent(flattenedComponent: String): Boolean {
        val component = ComponentName.unflattenFromString(flattenedComponent) ?: return false
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            this.component = component
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchPackage(packageName: String): Boolean {
        val intent = pm.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: return false
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchNavigation(
        defaultNavPackage: String,
        address: String,
        lat: Double?,
        lng: Double?
    ): Boolean {
        val isWaze = defaultNavPackage == LauncherSettings.WAZE_PACKAGE
        val uri = when {
            isWaze && lat != null && lng != null ->
                Uri.parse("https://waze.com/ul?ll=$lat,$lng&navigate=yes")
            isWaze ->
                Uri.parse("https://waze.com/ul?q=${Uri.encode(address)}&navigate=yes")
            lat != null && lng != null ->
                Uri.parse("google.navigation:q=$lat,$lng")
            else ->
                Uri.parse("google.navigation:q=${Uri.encode(address)}")
        }

        val targetedIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage(defaultNavPackage)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(targetedIntent) }.isSuccess) {
            return true
        }

        val genericIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(genericIntent) }.isSuccess) {
            return true
        }
        return launchPackage(defaultNavPackage)
    }
}
