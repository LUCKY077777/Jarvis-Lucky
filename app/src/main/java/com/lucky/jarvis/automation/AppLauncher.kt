package com.lucky.jarvis.automation

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.lucky.jarvis.data.repository.JarvisRepository
import com.lucky.jarvis.domain.model.InstalledAppInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min

sealed class AppLaunchOutcome {
    data class Launched(val appLabel: String, val packageName: String) : AppLaunchOutcome()
    data class Ambiguous(val query: String, val candidates: List<InstalledAppInfo>) : AppLaunchOutcome()
    data class NotInstalled(val query: String) : AppLaunchOutcome()
    data class Failed(val reason: String) : AppLaunchOutcome()
}

@Singleton
class AppLauncher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: JarvisRepository,
) {
    private val builtinAliases = mapOf(
        "insta" to "com.instagram.android",
        "instagram" to "com.instagram.android",
        "ig" to "com.instagram.android",
        "whatsapp" to "com.whatsapp",
        "wa" to "com.whatsapp",
        "whats app" to "com.whatsapp",
        "youtube" to "com.google.android.youtube",
        "yt" to "com.google.android.youtube",
        "chrome" to "com.android.chrome",
        "browser" to "com.android.chrome",
        "maps" to "com.google.android.apps.maps",
        "google maps" to "com.google.android.apps.maps",
        "gmail" to "com.google.android.gm",
        "mail" to "com.google.android.gm",
        "play store" to "com.android.vending",
        "playstore" to "com.android.vending",
        "spotify" to "com.spotify.music",
        "settings" to "com.android.settings",
        "setting" to "com.android.settings",
    )

    suspend fun getInstalledLauncherApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        activities.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == context.packageName) return@mapNotNull null
            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
            if (label.isEmpty()) return@mapNotNull null
            InstalledAppInfo(label = label, packageName = pkg)
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }

    suspend fun launchAppByName(query: String): AppLaunchOutcome {
        val cleanQuery = query.trim().lowercase()
        if (cleanQuery.isBlank()) return AppLaunchOutcome.Failed("No application name provided.")

        val installed = getInstalledLauncherApps()
        val customAliases = repository.getAllAliasesOnce()

        // 1. Check user-defined custom aliases
        customAliases.firstOrNull { it.alias.equals(cleanQuery, ignoreCase = true) }?.let { alias ->
            return launchPackage(alias.packageName, alias.appLabel)
        }

        // 2. Exact label match (handle duplicates)
        val exactMatches = installed.filter { it.label.equals(cleanQuery, ignoreCase = true) }
        if (exactMatches.size == 1) {
            return launchPackage(exactMatches.first().packageName, exactMatches.first().label)
        } else if (exactMatches.size > 1) {
            return AppLaunchOutcome.Ambiguous(query, exactMatches)
        }

        // 3. Built-in well-known package alias
        builtinAliases[cleanQuery]?.let { targetPkg ->
            val found = installed.firstOrNull { it.packageName == targetPkg }
            if (found != null) return launchPackage(found.packageName, found.label)
        }

        // 4. Contains / prefix match
        val containsMatches = installed.filter {
            val lbl = it.label.lowercase()
            lbl.contains(cleanQuery) || cleanQuery.contains(lbl)
        }
        if (containsMatches.size == 1) {
            return launchPackage(containsMatches.first().packageName, containsMatches.first().label)
        } else if (containsMatches.size > 1) {
            // If one is an exact word prefix, prefer it; otherwise ask clarification
            val startsWith = containsMatches.filter { it.label.lowercase().startsWith(cleanQuery) }
            if (startsWith.size == 1) {
                return launchPackage(startsWith.first().packageName, startsWith.first().label)
            }
            return AppLaunchOutcome.Ambiguous(query, containsMatches.take(4))
        }

        // 5. Fuzzy Levenshtein match for speech recognition typos
        val fuzzyBest = installed
            .map { it to similarity(cleanQuery, it.label.lowercase()) }
            .filter { it.second >= 0.68f }
            .sortedByDescending { it.second }

        if (fuzzyBest.isNotEmpty()) {
            val top = fuzzyBest.first()
            return launchPackage(top.first.packageName, top.first.label)
        }

        return AppLaunchOutcome.NotInstalled(query)
    }

    fun launchPackage(packageName: String, labelOverride: String? = null): AppLaunchOutcome {
        val pm = context.packageManager
        val launchIntent = pm.getLaunchIntentForPackage(packageName)
            ?: return AppLaunchOutcome.NotInstalled(labelOverride ?: packageName)
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return runCatching {
            context.startActivity(launchIntent)
            val label = labelOverride ?: runCatching {
                val appInfo = pm.getApplicationInfo(packageName, 0)
                pm.getApplicationLabel(appInfo).toString()
            }.getOrDefault(packageName)
            AppLaunchOutcome.Launched(label, packageName)
        }.getOrElse {
            AppLaunchOutcome.Failed(it.message ?: "Unable to launch $packageName")
        }
    }

    fun openDeepLink(uriString: String, preferredPackage: String? = null): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (!preferredPackage.isNullOrBlank()) {
                setPackage(preferredPackage)
            }
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            if (!preferredPackage.isNullOrBlank()) {
                val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching {
                    context.startActivity(fallback)
                    true
                }.getOrDefault(false)
            } else {
                false
            }
        }
    }

    fun isPackageInstalled(packageName: String): Boolean =
        context.packageManager.getLaunchIntentForPackage(packageName) != null

    private fun similarity(a: String, b: String): Float {
        val maxLen = maxOf(a.length, b.length)
        if (maxLen == 0) return 1f
        return 1f - (levenshtein(a, b).toFloat() / maxLen.toFloat())
    }

    private fun levenshtein(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                dp[j] = if (a[i - 1] == b[j - 1]) prev
                else 1 + min(min(dp[j - 1], dp[j]), prev)
                prev = temp
            }
        }
        return dp[b.length]
    }
}
