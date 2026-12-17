package com.example.monitor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.graphics.withClip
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tan

object MapSnapshotGenerator {

    private const val TILE_SIZE = 256

    private val tileClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .build()
    }

    suspend fun generateAndSave(
        context: Context,
        state: MonitorUiState
    ): Uri? = withContext(Dispatchers.IO) {
        val width = 1080
        val height = 760
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Base canvas background
        canvas.drawColor(Color.parseColor("#0B1120"))

        val mapTop = 98f
        val mapBottom = 556f
        val mapLeft = 28f
        val mapRight = width - 28f
        val mapRect = RectF(mapLeft, mapTop, mapRight, mapBottom)

        val points = state.routePoints
        val latest = state.currentLocation ?: points.lastOrNull()

        var renderedStreetTiles = false
        var projection: MercatorProjection? = null

        if (latest != null) {
            projection = buildProjection(points, latest, mapRect)
            val tiles = fetchTilesForProjection(projection)
            if (tiles.isNotEmpty()) {
                canvas.withClip(mapRect) {
                    canvas.drawColor(Color.parseColor("#E5E7EB"))
                    val tilePaint = Paint(Paint.FILTER_BITMAP_FLAG)
                    for ((coord, tileBitmap) in tiles) {
                        val left = mapRect.left + ((coord.x - projection.topLeftTileX) * TILE_SIZE).toFloat()
                        val top = mapRect.top + ((coord.y - projection.topLeftTileY) * TILE_SIZE).toFloat()
                        val dst = RectF(left, top, left + TILE_SIZE, top + TILE_SIZE)
                        canvas.drawBitmap(tileBitmap, Rect(0, 0, tileBitmap.width, tileBitmap.height), dst, tilePaint)
                        tileBitmap.recycle()
                    }
                }
                renderedStreetTiles = true
            }
        }

        if (!renderedStreetTiles) {
            drawFallbackGrid(canvas, mapRect)
        }

        // Subtle map border
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (renderedStreetTiles) Color.parseColor("#64748B") else Color.parseColor("#334155")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(mapRect, 22f, 22f, framePaint)

        // Header banner
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DC2626")
        }
        canvas.drawRect(0f, 0f, width.toFloat(), 80f, headerPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FEE2E2")
            textSize = 23f
            typeface = Typeface.MONOSPACE
        }
        val timeText = SimpleDateFormat("MMM dd, HH:mm:ss", Locale.US).format(Date())
        canvas.drawText("STRIDEGUARD EMERGENCY MAP", 28f, 51f, titlePaint)
        val timeWidth = subtitlePaint.measureText(timeText)
        canvas.drawText(timeText, width - 28f - timeWidth, 50f, subtitlePaint)

        // Draw route & emergency pin projected accurately onto the street map (or center)
        if (latest != null && projection != null) {
            canvas.withClip(mapRect) {
                if (points.size >= 2) {
                    val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#CC064E3B")
                        style = Paint.Style.STROKE
                        strokeWidth = 14f
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                    }
                    val routePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#10B981")
                        style = Paint.Style.STROKE
                        strokeWidth = 8f
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                    }
                    val path = Path()
                    points.forEachIndexed { idx, pt ->
                        val (px, py) = projection.toScreen(pt.latitude, pt.longitude)
                        if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    canvas.drawPath(path, outlinePaint)
                    canvas.drawPath(path, routePaint)

                    val startPt = points.first()
                    val (sx, sy) = projection.toScreen(startPt.latitude, startPt.longitude)
                    canvas.drawCircle(sx, sy, 13f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#059669") })
                    canvas.drawCircle(sx, sy, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                }

                val (ex, ey) = projection.toScreen(latest.latitude, latest.longitude)
                drawAlertBeacon(canvas, ex, ey)
            }
        } else {
            val centerX = (mapLeft + mapRight) / 2f
            val centerY = (mapTop + mapBottom) / 2f
            drawAlertBeacon(canvas, centerX, centerY - 20f)
            val noFixPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                textSize = 28f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("Awaiting GPS satellite lock", centerX, centerY + 70f, noFixPaint)
        }

        // Compass badge top-right of map frame
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CC0F172A") }
        canvas.drawRoundRect(RectF(mapRight - 134f, mapTop + 16f, mapRight - 16f, mapTop + 60f), 12f, 12f, badgeBg)
        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 21f
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText("GPS N ↑", mapRight - 118f, mapTop + 45f, badgeText)

        // OpenStreetMap attribution pill if street map rendered
        if (renderedStreetTiles) {
            val attrBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CCFFFFFF") }
            canvas.drawRoundRect(RectF(mapLeft + 14f, mapBottom - 44f, mapLeft + 270f, mapBottom - 12f), 10f, 10f, attrBg)
            val attrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
                textSize = 18f
                typeface = Typeface.SANS_SERIF
            }
            canvas.drawText("© OpenStreetMap contributors", mapLeft + 24f, mapBottom - 22f, attrPaint)
        }

        // Bottom telemetry card
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#131B2E")
        }
        canvas.drawRoundRect(RectF(28f, 574f, width - 28f, height - 24f), 20f, 20f, cardPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 21f
            typeface = Typeface.SANS_SERIF
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 29f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        val coordText = if (latest != null) {
            String.format(Locale.US, "%.6f, %.6f  (+/-%.0fm)", latest.latitude, latest.longitude, latest.accuracyMeters)
        } else {
            "Coordinates unavailable (no GPS fix yet)"
        }
        val distText = String.format(
            Locale.US,
            "%.2f mi  /  %.2f km   -   Idle: %s",
            state.distanceMiles,
            state.distanceKilometers,
            formatSeconds(state.secondsSinceMovement)
        )

        canvas.drawText("LAST KNOWN GPS COORDINATES", 56f, 616f, labelPaint)
        canvas.drawText(coordText, 56f, 654f, valuePaint)
        canvas.drawText(distText, 56f, 704f, labelPaint.apply {
            color = Color.parseColor("#34D399")
            textSize = 24f
        })

        try {
            val dir = File(context.cacheDir, "shared_maps").apply { mkdirs() }
            val outFile = File(dir, "emergency_location.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            bitmap.recycle()
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        } catch (_: Throwable) {
            bitmap.recycle()
            null
        }
    }

    private data class TileCoord(val z: Int, val x: Int, val y: Int)

    private data class MercatorProjection(
        val zoom: Int,
        val topLeftTileX: Double,
        val topLeftTileY: Double,
        val mapRect: RectF
    ) {
        fun toScreen(lat: Double, lon: Double): Pair<Float, Float> {
            val (tx, ty) = latLonToTile(lat, lon, zoom)
            val px = mapRect.left + ((tx - topLeftTileX) * TILE_SIZE).toFloat()
            val py = mapRect.top + ((ty - topLeftTileY) * TILE_SIZE).toFloat()
            return px to py
        }
    }

    private fun buildProjection(
        points: List<GeoPoint>,
        latest: GeoPoint,
        mapRect: RectF
    ): MercatorProjection {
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
        val usableW = (mapRect.width() - 120f).coerceAtLeast(256f)
        val usableH = (mapRect.height() - 120f).coerceAtLeast(200f)

        var chosenZoom = 16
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
        val halfTilesX = (mapRect.width() / 2.0) / TILE_SIZE
        val halfTilesY = (mapRect.height() / 2.0) / TILE_SIZE
        return MercatorProjection(
            zoom = chosenZoom,
            topLeftTileX = centerTx - halfTilesX,
            topLeftTileY = centerTy - halfTilesY,
            mapRect = mapRect
        )
    }

    private suspend fun fetchTilesForProjection(
        projection: MercatorProjection
    ): List<Pair<TileCoord, Bitmap>> = withTimeoutOrNull(3500L) {
        coroutineScope {
            val z = projection.zoom
            val maxIndex = 1 shl z
            val xStart = floor(projection.topLeftTileX).toInt()
            val xEnd = ceil(projection.topLeftTileX + projection.mapRect.width() / TILE_SIZE).toInt() - 1
            val yStart = floor(projection.topLeftTileY).toInt()
            val yEnd = ceil(projection.topLeftTileY + projection.mapRect.height() / TILE_SIZE).toInt() - 1

            val jobs = mutableListOf<kotlinx.coroutines.Deferred<Pair<TileCoord, Bitmap>?>>()
            for (x in xStart..xEnd) {
                for (y in yStart..yEnd) {
                    if (y !in 0 until maxIndex) continue
                    val wrappedX = ((x % maxIndex) + maxIndex) % maxIndex
                    val drawCoord = TileCoord(z, x, y)
                    jobs += async(Dispatchers.IO) {
                        val bmp = downloadOsmTile(z, wrappedX, y)
                        bmp?.let { drawCoord to it }
                    }
                }
            }
            jobs.awaitAll().filterNotNull()
        }
    } ?: emptyList()

    private fun downloadOsmTile(z: Int, x: Int, y: Int): Bitmap? {
        val url = "https://tile.openstreetmap.org/$z/$x/$y.png"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "StrideGuard/1.1 (Android Safety App; https://www.theFrankes.com)")
            .build()
        return try {
            tileClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body?.bytes() ?: return null
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun latLonToTile(lat: Double, lon: Double, zoom: Int): Pair<Double, Double> {
        val clampedLat = lat.coerceIn(-85.0511, 85.0511)
        val n = (1 shl zoom).toDouble()
        val tx = (lon + 180.0) / 360.0 * n
        val latRad = Math.toRadians(clampedLat)
        val ty = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
        return tx to ty
    }

    private fun drawFallbackGrid(canvas: Canvas, mapRect: RectF) {
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            strokeWidth = 2f
        }
        val minorGridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#131C31")
            strokeWidth = 1f
        }
        var gx = mapRect.left
        while (gx <= mapRect.right) {
            canvas.drawLine(gx, mapRect.top, gx, mapRect.bottom, minorGridPaint)
            gx += 50f
        }
        var gy = mapRect.top
        while (gy <= mapRect.bottom) {
            canvas.drawLine(mapRect.left, gy, mapRect.right, gy, minorGridPaint)
            gy += 50f
        }
        for (i in 0..4) {
            val x = mapRect.left + mapRect.width() * (i / 4f)
            canvas.drawLine(x, mapRect.top, x, mapRect.bottom, gridPaint)
        }
        for (j in 0..3) {
            val y = mapRect.top + mapRect.height() * (j / 3f)
            canvas.drawLine(mapRect.left, y, mapRect.right, y, gridPaint)
        }
    }

    private fun drawAlertBeacon(canvas: Canvas, cx: Float, cy: Float) {
        canvas.drawCircle(cx, cy, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#44EF4444") })
        canvas.drawCircle(cx, cy, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#88EF4444") })
        canvas.drawCircle(cx, cy, 15f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DC2626") })
        canvas.drawCircle(cx, cy, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    }

    private fun formatSeconds(totalSeconds: Long): String {
        val m = totalSeconds / 60
        val s = totalSeconds % 60
        return String.format(Locale.US, "%02d:%02d", m, s)
    }
}
