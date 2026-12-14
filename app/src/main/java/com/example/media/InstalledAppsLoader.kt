package com.example.media

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.core.content.FileProvider
import com.example.data.InstalledAppItem
import com.example.data.MediaItem
import com.example.data.MediaKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class InstalledAppsLoader(private val context: Context) {

    private val iconCache = object : LruCache<String, Bitmap>(64) {}

    suspend fun loadLaunchableApps(): List<InstalledAppItem> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val seenPackages = HashSet<String>()
        val result = mutableListOf<InstalledAppItem>()

        for (info in resolved) {
            val appInfo = info.activityInfo?.applicationInfo ?: continue
            val pkg = appInfo.packageName ?: continue
            if (!seenPackages.add(pkg)) continue

            val apkPath = appInfo.publicSourceDir ?: appInfo.sourceDir ?: continue
            val apkFile = File(apkPath)
            if (!apkFile.exists() || !apkFile.canRead()) continue

            val label = runCatching { info.loadLabel(pm).toString() }
                .getOrNull()?.takeIf { it.isNotBlank() } ?: pkg

            val versionName = runCatching {
                val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                pkgInfo.versionName ?: "1.0"
            }.getOrDefault("1.0")

            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0

            result.add(
                InstalledAppItem(
                    packageName = pkg,
                    appName = label,
                    versionName = versionName,
                    sourceApkPath = apkPath,
                    sizeBytes = apkFile.length(),
                    isSystemApp = isSystem
                )
            )
        }

        result.sortedWith(
            compareBy<InstalledAppItem> { it.isSystemApp }
                .thenBy { it.appName.lowercase() }
        )
    }

    suspend fun getAppIcon(packageName: String): Bitmap? = withContext(Dispatchers.IO) {
        iconCache.get(packageName)?.let { return@withContext it }
        val bmp = runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            drawableToBitmap(drawable, 128)
        }.getOrNull()
        if (bmp != null) {
            iconCache.put(packageName, bmp)
        }
        bmp
    }

    suspend fun prepareApkShareItem(app: InstalledAppItem): MediaItem? = withContext(Dispatchers.IO) {
        runCatching {
            val source = File(app.sourceApkPath)
            if (!source.exists()) return@withContext null

            val dir = File(context.cacheDir, "shared_apks").apply { mkdirs() }
            val safeName = app.appName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                .trim('_')
                .ifEmpty { app.packageName }
            val safeVersion = app.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val fileName = "${safeName}_v${safeVersion}.apk"
            val dest = File(dir, fileName)

            if (!dest.exists() || dest.length() != source.length()) {
                source.inputStream().use { input ->
                    dest.outputStream().use { output ->
                        input.copyTo(output, bufferSize = 65536)
                    }
                }
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                dest
            )

            MediaItem(
                id = "app_${app.packageName}",
                uri = uri,
                displayName = fileName,
                sizeBytes = dest.length(),
                durationMs = 0L,
                mimeType = "application/vnd.android.package-archive",
                kind = MediaKind.APP,
                subtitle = "${app.appName} • v${app.versionName}",
                packageName = app.packageName
            )
        }.getOrNull()
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
