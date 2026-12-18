package com.example.monitor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tan

data class OsmTileKey(val z: Int, val x: Int, val y: Int) {
    val cacheKey: String get() = "${z}_${x}_${y}"
}

data class OsmViewport(
    val zoom: Int,
    val topLeftTileX: Double,
    val topLeftTileY: Double,
    val widthPx: Float,
    val heightPx: Float
) {
    fun toScreen(lat: Double, lon: Double): Pair<Float, Float> {
        val (tx, ty) = OsmMapTileCache.latLonToTile(lat, lon, zoom)
        val px = ((tx - topLeftTileX) * OsmMapTileCache.TILE_SIZE).toFloat()
        val py = ((ty - topLeftTileY) * OsmMapTileCache.TILE_SIZE).toFloat()
        return px to py
    }

    fun visibleTileCoords(): List<Pair<OsmTileKey, OsmTileKey>> {
        val maxIndex = 1 shl zoom
        val xStart = floor(topLeftTileX).toInt()
        val xEnd = ceil(topLeftTileX + widthPx / OsmMapTileCache.TILE_SIZE).toInt() - 1
        val yStart = floor(topLeftTileY).toInt()
        val yEnd = ceil(topLeftTileY + heightPx / OsmMapTileCache.TILE_SIZE).toInt() - 1
        val result = mutableListOf<Pair<OsmTileKey, OsmTileKey>>()
        for (x in xStart..xEnd) {
            for (y in yStart..yEnd) {
                if (y !in 0 until maxIndex) continue
                val wrappedX = ((x % maxIndex) + maxIndex) % maxIndex
                result += OsmTileKey(zoom, x, y) to OsmTileKey(zoom, wrappedX, y)
            }
        }
        return result
    }
}

object OsmMapTileCache {

    const val TILE_SIZE = 256

    private val memoryCache = LruCache<String, Bitmap>(72)

    private val tileClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .build()
    }

    fun buildViewport(
        points: List<GeoPoint>,
        latest: GeoPoint,
        widthPx: Float,
        heightPx: Float,
        defaultZoom: Int = 16
    ): OsmViewport {
        val all = if (points.isNotEmpty()) points + latest else listOf(latest)
        var minLat = Double.MAX_VALUE
        var maxLat = -Double.MAX_VALUE
        var minLon = Double.MAX_VALUE
        var maxLon = -Double.MAX_VALUE
        for (p in all) {
            minLat = min(minLat, p.latitude)
            maxLat = max(maxLat, p.latitude)
            minLon = min(minLon, p.longitude)
            maxLon = max(maxLon, p.longitude)
        }

        val centerLat = (minLat + maxLat) / 2.0
        val centerLon = (minLon + maxLon) / 2.0
        val usableW = max(160f, widthPx - 80f)
        val usableH = max(120f, heightPx - 64f)

        var chosenZoom = defaultZoom
        if (all.size >= 2 && (maxLat - minLat > 0.0001 || maxLon - minLon > 0.0001)) {
            for (z in 17 downTo 11) {
                val (tx1, ty1) = latLonToTile(maxLat, minLon, z)
                val (tx2, ty2) = latLonToTile(minLat, maxLon, z)
                val spanPxX = (tx2 - tx1) * TILE_SIZE
                val spanPxY = (ty2 - ty1) * TILE_SIZE
                if (spanPxX <= usableW && spanPxY <= usableH) {
                    chosenZoom = z
                    break
                }
            }
        }

        val (centerTx, centerTy) = latLonToTile(centerLat, centerLon, chosenZoom)
        val halfTilesX = (widthPx / 2.0) / TILE_SIZE
        val halfTilesY = (heightPx / 2.0) / TILE_SIZE
        return OsmViewport(
            zoom = chosenZoom,
            topLeftTileX = centerTx - halfTilesX,
            topLeftTileY = centerTy - halfTilesY,
            widthPx = widthPx,
            heightPx = heightPx
        )
    }

    suspend fun getTilesForViewport(
        context: Context,
        viewport: OsmViewport,
        timeoutMs: Long = 3500L
    ): List<Pair<OsmTileKey, Bitmap>> = withContext(Dispatchers.IO) {
        val pairs = viewport.visibleTileCoords()
        withTimeoutOrNull(timeoutMs) {
            coroutineScope {
                pairs.map { (drawCoord, fetchCoord) ->
                    async(Dispatchers.IO) {
                        val bmp = getOrFetchTile(context, fetchCoord)
                        bmp?.let { drawCoord to it }
                    }
                }.awaitAll().filterNotNull()
            }
        } ?: emptyList()
    }

    private fun getOrFetchTile(context: Context, key: OsmTileKey): Bitmap? {
        memoryCache.get(key.cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached
        }

        val dir = File(context.cacheDir, "osm_tiles").apply { mkdirs() }
        val cacheFile = File(dir, "${key.cacheKey}.png")
        if (cacheFile.exists() && cacheFile.length() > 0L) {
            val fromDisk = BitmapFactory.decodeFile(cacheFile.absolutePath)
            if (fromDisk != null) {
                memoryCache.put(key.cacheKey, fromDisk)
                return fromDisk
            }
        }

        val url = "https://tile.openstreetmap.org/${key.z}/${key.x}/${key.y}.png"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "StrideGuard/1.1 (Android Safety App; https://www.theFrankes.com)")
            .build()

        return try {
            tileClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body?.bytes() ?: return null
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                try {
                    FileOutputStream(cacheFile).use { fos -> fos.write(bytes) }
                } catch (_: Throwable) {
                }
                memoryCache.put(key.cacheKey, bmp)
                bmp
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun latLonToTile(lat: Double, lon: Double, zoom: Int): Pair<Double, Double> {
        val clampedLat = lat.coerceIn(-85.0511, 85.0511)
        val n = (1 shl zoom).toDouble()
        val tx = (lon + 180.0) / 360.0 * n
        val latRad = Math.toRadians(clampedLat)
        val ty = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
        return tx to ty
    }
}
