package com.example.engine

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.domain.model.BrowserAppOption

class BrowserManager {

    private var lastLaunchedUrl: String? = null
    private var lastLaunchedAtMs: Long = 0L

    private val knownBrowsers = setOf(
        "com.android.chrome",
        "com.brave.browser",
        "org.mozilla.firefox",
        "com.microsoft.emmx",
        "com.opera.browser",
        "com.sec.android.app.sbrowser",
        "com.kiwibrowser.browser",
        "com.duckduckgo.mobile.android",
        "com.vivaldi.browser"
    )

    fun isBrowserPackage(packageName: String): Boolean {
        val pkg = packageName.lowercase()
        return pkg in knownBrowsers ||
            pkg.contains("browser") ||
            pkg.contains("chrome") ||
            pkg.contains("firefox") ||
            pkg.contains("brave")
    }

    fun getInstalledBrowsers(context: Context): List<BrowserAppOption> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://pr.social/tasks")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        }

        val options = mutableListOf(
            BrowserAppOption(
                packageName = "",
                displayName = "Navigateur par défaut du système",
                isDefaultOption = true
            )
        )

        val seen = mutableSetOf<String>()
        resolveInfos.forEach { info ->
            val pkg = info.activityInfo?.packageName ?: return@forEach
            if (pkg == context.packageName || !seen.add(pkg)) return@forEach
            val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
            options.add(BrowserAppOption(packageName = pkg, displayName = label))
        }
        return options
    }

    fun openUrlInBrowser(
        context: Context,
        url: String,
        preferredPackageName: String,
        force: Boolean = false
    ): Boolean {
        val now = System.currentTimeMillis()
        if (!force && lastLaunchedUrl == url && (now - lastLaunchedAtMs) < 4_000L) {
            return false
        }

        val uri = Uri.parse(url)
        val targetedIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (preferredPackageName.isNotBlank()) {
                setPackage(preferredPackageName)
            }
        }

        val launched = runCatching {
            context.startActivity(targetedIntent)
            true
        }.getOrElse {
            if (preferredPackageName.isNotBlank()) {
                val fallbackIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching {
                    context.startActivity(fallbackIntent)
                    true
                }.getOrDefault(false)
            } else {
                false
            }
        }

        if (launched) {
            lastLaunchedUrl = url
            lastLaunchedAtMs = now
        }
        return launched
    }
}
