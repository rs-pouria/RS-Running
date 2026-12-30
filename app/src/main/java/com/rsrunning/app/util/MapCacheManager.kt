package com.rsrunning.app.util

import android.content.Context
import java.io.File

/**
 * Local offline map tile cache inspector & cleanup helper.
 * Intentionally does NOT bulk-prefetch tiles from tile.openstreetmap.org to respect
 * the OpenStreetMap tile usage policy.
 */
object MapCacheManager {
    private fun tileDir(context: Context): File = File(context.cacheDir, "osmdroid_tiles")

    fun cacheSizeBytes(context: Context): Long {
        val dir = tileDir(context)
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun cacheSizeMb(context: Context): Double = cacheSizeBytes(context) / (1024.0 * 1024.0)

    fun clearCache(context: Context): Boolean = runCatching {
        val dir = tileDir(context)
        if (dir.exists()) dir.deleteRecursively()
        dir.mkdirs()
    }.getOrDefault(false)
}
