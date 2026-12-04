package com.routepilot.app.domain.importer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.location.Location
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.routepilot.app.domain.geocoding.PhotonNominatimGeocoder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

enum class SheetScanMode(val label: String) {
    OFFLINE_OCR("Offline Smart OCR"),
    ONLINE_PUBLIC_OCR("Online Public OCR"),
    ONLINE_AI_VISION("Online AI Vision (Gemini)")
}

@Serializable
data class ExtractedSheetStop(
    val id: String = UUID.randomUUID().toString(),
    val dropSeq: String = "",
    val name: String,
    val address: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val timeWindowStart: String? = null,
    val timeWindowEnd: String? = null,
    val orderNo: String = "",
    val qty: String = "",
    val notes: String = "",
    val mergedCount: Int = 1,
    val selected: Boolean = true
)

data class SheetScanResult(
    val stops: List<ExtractedSheetStop>,
    val modeUsed: SheetScanMode,
    val pagesProcessed: Int,
    val rawDetectedLines: Int = 0
)

@Singleton
class DeliverySheetImageParser @Inject constructor(
    @ApplicationContext private val context: Context,
    private val baseOkHttpClient: OkHttpClient,
    private val geocoder: PhotonNominatimGeocoder
) {
    private val json = Json { ignoreUnknownKeys = true }

    // Dedicated client with 90s read timeout for Gemini Vision multi-row table extraction
    private val visionHttpClient: OkHttpClient by lazy {
        baseOkHttpClient.newBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .build()
    }

    private val latinRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun parseDeliverySheetImages(
        imageUris: List<Uri>,
        mode: SheetScanMode,
        geminiApiKey: String,
        mergeDuplicates: Boolean,
        countryCode: String
    ): SheetScanResult = withContext(Dispatchers.IO) {
        val allRawStops = mutableListOf<ExtractedSheetStop>()
        var totalLines = 0

        if (mode == SheetScanMode.ONLINE_AI_VISION && geminiApiKey.trim().isBlank()) {
            throw IllegalStateException("Gemini API Key is required for Online AI Vision. Please add your API key first.")
        }

        for (uri in imageUris) {
            val bitmap = loadNormalizedBitmap(uri, maxDimension = 2800) ?: continue

            when (mode) {
                SheetScanMode.ONLINE_AI_VISION -> {
                    val aiStops = parseWithGeminiVision(bitmap, geminiApiKey.trim())
                    allRawStops.addAll(aiStops)
                }
                SheetScanMode.ONLINE_PUBLIC_OCR -> {
                    val publicStops = parseWithOnlinePublicOcr(bitmap)
                    allRawStops.addAll(publicStops)
                }
                SheetScanMode.OFFLINE_OCR -> {
                    val (ocrStops, lineCount) = parseWithOfflineMlKit(bitmap)
                    totalLines += lineCount
                    allRawStops.addAll(ocrStops)
                }
            }
        }

        // Resolve missing coordinates for address-only sheets via Photon/Nominatim
        val geocoded = allRawStops.map { stop ->
            if (stop.latitude != null && stop.longitude != null) {
                stop
            } else {
                val query = stop.address.ifBlank { stop.name }
                val hit = runCatching {
                    geocoder.searchAddress(query, countryCode = countryCode).firstOrNull()
                }.getOrNull()
                if (hit != null) {
                    stop.copy(latitude = hit.latitude, longitude = hit.longitude)
                } else {
                    stop
                }
            }
        }

        val finalStops = if (mergeDuplicates) {
            mergeDuplicateCustomers(geocoded)
        } else {
            geocoded
        }

        SheetScanResult(
            stops = finalStops,
            modeUsed = mode,
            pagesProcessed = imageUris.size,
            rawDetectedLines = totalLines
        )
    }

    /**
     * Merges rows belonging to the same customer (same dropSeq + name, or same normalized name + coordinates within 45m).
     */
    fun mergeDuplicateCustomers(stops: List<ExtractedSheetStop>): List<ExtractedSheetStop> {
        val merged = mutableListOf<ExtractedSheetStop>()
        for (candidate in stops) {
            val existingIdx = merged.indexOfFirst { existing ->
                isSameCustomer(existing, candidate)
            }
            if (existingIdx == -1) {
                merged.add(candidate)
            } else {
                val prev = merged[existingIdx]
                val combinedOrders = listOf(prev.orderNo, candidate.orderNo)
                    .flatMap { it.split(",") }
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(", ")

                val combinedQty = mergeQtyStrings(prev.qty, candidate.qty)
                val combinedNotes = buildList {
                    if (prev.notes.isNotBlank()) add(prev.notes)
                    if (candidate.notes.isNotBlank() && candidate.notes != prev.notes) add(candidate.notes)
                }.distinct().joinToString(" | ")

                merged[existingIdx] = prev.copy(
                    dropSeq = prev.dropSeq.ifBlank { candidate.dropSeq },
                    address = if (prev.address.length >= candidate.address.length) prev.address else candidate.address,
                    latitude = prev.latitude ?: candidate.latitude,
                    longitude = prev.longitude ?: candidate.longitude,
                    timeWindowStart = prev.timeWindowStart ?: candidate.timeWindowStart,
                    timeWindowEnd = prev.timeWindowEnd ?: candidate.timeWindowEnd,
                    orderNo = combinedOrders,
                    qty = combinedQty,
                    notes = combinedNotes,
                    mergedCount = prev.mergedCount + candidate.mergedCount
                )
            }
        }
        return merged
    }

    private fun isSameCustomer(a: ExtractedSheetStop, b: ExtractedSheetStop): Boolean {
        val nameA = normalizeNameKey(a.name)
        val nameB = normalizeNameKey(b.name)
        if (nameA.isBlank() || nameB.isBlank()) return false

        val sameName = nameA == nameB ||
            (nameA.length > 6 && nameB.length > 6 && (nameA.contains(nameB) || nameB.contains(nameA)))

        val sameDropSeq = a.dropSeq.isNotBlank() && b.dropSeq.isNotBlank() && a.dropSeq == b.dropSeq

        val sameCoords = if (a.latitude != null && a.longitude != null && b.latitude != null && b.longitude != null) {
            val res = FloatArray(1)
            Location.distanceBetween(a.latitude, a.longitude, b.latitude, b.longitude, res)
            res[0] <= 45f
        } else {
            false
        }

        return (sameName && sameCoords) ||
            (sameName && sameDropSeq) ||
            (sameDropSeq && sameCoords)
    }

    private fun normalizeNameKey(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9]"), "")

    private fun mergeQtyStrings(q1: String, q2: String): String {
        val n1 = q1.trim().toIntOrNull()
        val n2 = q2.trim().toIntOrNull()
        return when {
            n1 != null && n2 != null -> "${n1 + n2}"
            q1.isNotBlank() && q2.isNotBlank() -> "$q1 + $q2"
            else -> q1.ifBlank { q2 }
        }
    }

    // ------------------------------------------------------------------------
    // Engine 1: Company-Calibrated Offline ML Kit Latin OCR Engine
    // ------------------------------------------------------------------------

    private data class ColumnBounds(
        val dropSeqMaxX: Int,
        val orderMinX: Int,
        val orderMaxX: Int,
        val nameMinX: Int,
        val nameMaxX: Int,
        val addressMinX: Int,
        val addressMaxX: Int,
        val latMinX: Int,
        val latMaxX: Int,
        val lngMinX: Int,
        val lngMaxX: Int,
        val serviceMinX: Int,
        val headerBottomY: Int
    )

    private data class CoordAnchorRow(
        val lat: Double,
        val lng: Double,
        val anchorY: Int,
        val anchorX: Int
    )

    private suspend fun parseWithOfflineMlKit(bitmap: Bitmap): Pair<List<ExtractedSheetStop>, Int> {
        val enhancedBitmap = enhanceForOcr(bitmap)
        val visionText = recognizeTextSuspend(InputImage.fromBitmap(enhancedBitmap, 0))
        val imgWidth = enhancedBitmap.width.coerceAtLeast(1)
        if (enhancedBitmap !== bitmap) enhancedBitmap.recycle()

        val allLines = visionText.textBlocks
            .flatMap { it.lines }
            .filter { it.boundingBox != null }
        if (allLines.isEmpty()) return emptyList<ExtractedSheetStop>() to 0

        val allElements = allLines.flatMap { it.elements }.filter { it.boundingBox != null }
        val heights = allLines.map { it.boundingBox!!.height().coerceAtLeast(1) }.sorted()
        val medianHeight = heights[heights.size / 2]

        // 1. Lock onto the ACTUAL table header row (ignoring "Driver Name" above the table!)
        val cols = detectTableColumnBounds(allElements, imgWidth)
        if (cols == null) {
            return parseGenericBandsFallback(allElements, imgWidth, medianHeight) to allLines.size
        }

        val dataElements = allElements.filter { it.boundingBox!!.centerY() > cols.headerBottomY }
        if (dataElements.isEmpty()) return emptyList<ExtractedSheetStop>() to allLines.size

        // 2. Find every Latitude & Longitude anchor in the calibrated coordinate columns
        val latCandidates = dataElements
            .filter { it.boundingBox!!.centerX() in cols.latMinX..cols.latMaxX }
            .mapNotNull { el ->
                repairAndParseCoordinate(el.text, isLat = true)?.let { lat ->
                    el to lat
                }
            }
            .sortedBy { it.first.boundingBox!!.centerY() }

        val lngCandidates = dataElements
            .filter { it.boundingBox!!.centerX() in cols.lngMinX..cols.lngMaxX }
            .mapNotNull { el ->
                repairAndParseCoordinate(el.text, isLat = false)?.let { lng ->
                    el to lng
                }
            }
            .sortedBy { it.first.boundingBox!!.centerY() }

        // Pair each Latitude with the closest Longitude on the same row
        val rowTolerance = (medianHeight * 1.25f).toInt().coerceIn(18, 52)
        val usedLngIndices = mutableSetOf<Int>()
        val anchors = mutableListOf<CoordAnchorRow>()

        for ((latEl, latVal) in latCandidates) {
            val latY = latEl.boundingBox!!.centerY()
            var bestIdx = -1
            var bestDy = Int.MAX_VALUE
            lngCandidates.forEachIndexed { idx, (lngEl, _) ->
                if (idx !in usedLngIndices) {
                    val dy = abs(lngEl.boundingBox!!.centerY() - latY)
                    if (dy <= rowTolerance && dy < bestDy) {
                        bestDy = dy
                        bestIdx = idx
                    }
                }
            }
            if (bestIdx >= 0) {
                usedLngIndices.add(bestIdx)
                val lngEl = lngCandidates[bestIdx].first
                val lngVal = lngCandidates[bestIdx].second
                anchors.add(
                    CoordAnchorRow(
                        lat = latVal,
                        lng = lngVal,
                        anchorY = (latY + lngEl.boundingBox!!.centerY()) / 2,
                        anchorX = (latEl.boundingBox!!.centerX() + lngEl.boundingBox!!.centerX()) / 2
                    )
                )
            }
        }

        if (anchors.isEmpty()) {
            return parseGenericBandsFallback(dataElements, imgWidth, medianHeight) to allLines.size
        }

        // Estimate typical vertical pitch between consecutive rows
        val diffs = anchors.zipWithNext { a, b -> b.anchorY - a.anchorY }.filter { it > 10 }.sorted()
        val medianPitch = diffs.getOrNull(diffs.size / 2) ?: (medianHeight * 2.2f).toInt()

        // Find left-side Order No anchors for per-row dual-anchor slope compensation
        val orderAnchors = dataElements
            .filter {
                it.boundingBox!!.centerX() in cols.orderMinX..cols.orderMaxX &&
                    cleanEnglishOnly(it.text).matches(Regex("\\d{7,14}"))
            }
            .sortedBy { it.boundingBox!!.centerY() }

        val defaultPageSlope = estimatePageSlope(allElements, cols)
        val extracted = mutableListOf<ExtractedSheetStop>()

        for (i in anchors.indices) {
            val anchor = anchors[i]
            val prevY = if (i > 0) anchors[i - 1].anchorY else (anchor.anchorY - medianPitch)
            val nextY = if (i < anchors.lastIndex) anchors[i + 1].anchorY else (anchor.anchorY + medianPitch)

            // Pair this row's right coordinate anchor with its left Order No anchor to get exact per-row tilt
            val matchingOrder = orderAnchors.minByOrNull { ord ->
                val expectedY = anchor.anchorY + ((ord.boundingBox!!.centerX() - anchor.anchorX) * defaultPageSlope).toInt()
                abs(ord.boundingBox!!.centerY() - expectedY)
            }?.takeIf { ord ->
                val expectedY = anchor.anchorY + ((ord.boundingBox!!.centerX() - anchor.anchorX) * defaultPageSlope).toInt()
                abs(ord.boundingBox!!.centerY() - expectedY) <= (medianPitch * 0.6f)
            }

            val rowSlope = if (matchingOrder != null) {
                val dx = (anchor.anchorX - matchingOrder.boundingBox!!.centerX()).toFloat()
                val dy = (anchor.anchorY - matchingOrder.boundingBox!!.centerY()).toFloat()
                if (abs(dx) > 120f) (dy / dx).coerceIn(-0.08f, 0.08f) else defaultPageSlope
            } else {
                defaultPageSlope
            }

            // On this sheet, anchors sit near line 1 of the row; top offset is small, bottom extends to next row
            val rawTopOffset = minOf(
                ((anchor.anchorY - prevY) * 0.42f).toInt(),
                (medianHeight * 1.1f).toInt()
            ).coerceAtLeast(medianHeight / 2)

            val rawBottomOffset = ((nextY - anchor.anchorY) * 0.68f).toInt()
                .coerceIn(medianHeight, (medianPitch * 0.92f).toInt())

            fun elementsInColumn(minX: Int, maxX: Int): List<Text.Element> {
                return dataElements.filter { el ->
                    val box = el.boundingBox!!
                    val cx = box.centerX()
                    if (cx !in minX..maxX) return@filter false
                    val expectedAnchorYAtX = anchor.anchorY + ((cx - anchor.anchorX) * rowSlope).toInt()
                    val topBound = expectedAnchorYAtX - rawTopOffset
                    val bottomBound = expectedAnchorYAtX + rawBottomOffset
                    box.centerY() in topBound..bottomBound
                }.sortedWith(compareBy({ it.boundingBox!!.centerY() / (medianHeight / 2 + 1) }, { it.boundingBox!!.left }))
            }

            // Extract Drop Seq & Order No
            val dropSeqEl = elementsInColumn(0, cols.dropSeqMaxX)
                .map { cleanEnglishOnly(it.text) }
                .firstOrNull { it.matches(Regex("\\d{1,3}")) } ?: ""

            val orderEl = matchingOrder?.let { cleanEnglishOnly(it.text) }
                ?: elementsInColumn(cols.orderMinX, cols.orderMaxX)
                    .map { cleanEnglishOnly(it.text) }
                    .firstOrNull { it.matches(Regex("\\d{7,14}")) } ?: ""

            // Extract English Customer Name strictly inside Cust. Name column
            val nameRaw = elementsInColumn(cols.nameMinX, cols.nameMaxX)
                .map { cleanEnglishOnly(it.text) }
                .map { stripNonNameTokens(it) }
                .filter { it.isNotBlank() && !isHeaderOrFooterNoise(it) }
                .joinToString(" ")
                .replace(Regex("\\s+"), " ")
                .trim()

            // Extract English Address if any exists in Address column
            val addrRaw = elementsInColumn(cols.addressMinX, cols.addressMaxX)
                .map { cleanEnglishOnly(it.text) }
                .map { stripNonNameTokens(it) }
                .filter { it.length >= 3 && it.any { c -> c.isLetter() } && !isHeaderOrFooterNoise(it) }
                .joinToString(" ")
                .replace(Regex("\\s+"), " ")
                .trim()

            // Extract Service Time window
            val serviceFlat = elementsInColumn(cols.serviceMinX, imgWidth)
                .joinToString(" ") { cleanEnglishOnly(it.text) }
            val twMatch = TIME_WINDOW_REGEX.find(serviceFlat)
            val twStart = twMatch?.groupValues?.getOrNull(1)?.padTimeHhMm()
            val twEnd = twMatch?.groupValues?.getOrNull(2)?.padTimeHhMm()

            val finalName = nameRaw.ifBlank {
                addrRaw.ifBlank { "Stop #${extracted.size + 1}" }
            }

            extracted.add(
                ExtractedSheetStop(
                    dropSeq = dropSeqEl,
                    name = finalName,
                    address = addrRaw,
                    latitude = anchor.lat,
                    longitude = anchor.lng,
                    timeWindowStart = twStart,
                    timeWindowEnd = twEnd,
                    orderNo = orderEl
                )
            )
        }

        return extracted to allLines.size
    }

    private fun detectTableColumnBounds(elements: List<Text.Element>, imgWidth: Int): ColumnBounds? {
        // Anchor on "Latitude" or "Longitude" ("Longitu-de") in the table header (never collides with "Driver Name"!)
        val latHeader = elements.firstOrNull {
            val t = it.text.lowercase().trim('.', ':')
            t == "latitude" || t.startsWith("latit")
        }
        val lngHeader = elements.firstOrNull {
            val t = it.text.lowercase().trim('.', ':')
            t == "longitude" || t.startsWith("longit")
        }
        val anchorHeader = latHeader ?: lngHeader ?: return null

        val headerY = anchorHeader.boundingBox!!.centerY()
        val headerBand = elements.filter { abs(it.boundingBox!!.centerY() - headerY) <= 60 }

        val orderWord = headerBand.firstOrNull { it.text.lowercase().contains("order") }
        val codeWord = headerBand.firstOrNull { it.text.lowercase().trim('.', ':') == "code" }
        val nameWord = headerBand.firstOrNull { it.text.lowercase().trim('.', ':') == "name" }
        val addrWord = headerBand.firstOrNull {
            val t = it.text.lowercase()
            t.contains("address") || t.contains("addr")
        }
        val qtyWord = headerBand.firstOrNull {
            val t = it.text.lowercase().trim('.', ':')
            t == "qty" || t == "pallet"
        }
        val serviceWord = headerBand.firstOrNull { it.text.lowercase().contains("service") }

        val dropSeqMaxX = orderWord?.boundingBox?.left?.minus(2) ?: (imgWidth * 0.065f).toInt()
        val orderMinX = dropSeqMaxX
        val orderMaxX = codeWord?.boundingBox?.left?.minus(18) ?: (imgWidth * 0.135f).toInt()

        val nameMinX = codeWord?.boundingBox?.right?.plus(6)
            ?: nameWord?.boundingBox?.left?.minus((imgWidth * 0.02f).toInt())
            ?: (imgWidth * 0.195f).toInt()

        // Cust. Address header is centered in its column, so the actual divider is between Name.right and Address.left
        val rawAddrLeft = addrWord?.boundingBox?.left
        val nameMaxX = if (rawAddrLeft != null && nameWord != null) {
            minOf(rawAddrLeft - 10, ((nameWord.boundingBox!!.right + rawAddrLeft) / 2) + (imgWidth * 0.02f).toInt())
        } else {
            nameMinX + (imgWidth * 0.155f).toInt()
        }

        val addrMinX = nameMaxX + 2
        val addrMaxX = qtyWord?.boundingBox?.left?.minus(6) ?: (imgWidth * 0.51f).toInt()

        val latCenter = latHeader?.boundingBox?.centerX() ?: (imgWidth * 0.80f).toInt()
        val lngCenter = lngHeader?.boundingBox?.centerX() ?: (imgWidth * 0.86f).toInt()
        val coordHalfWidth = (imgWidth * 0.042f).toInt().coerceAtLeast(35)

        val latMinX = (latHeader?.boundingBox?.left?.minus(16) ?: (latCenter - coordHalfWidth))
        val latMaxX = (latHeader?.boundingBox?.right?.plus(16) ?: (latCenter + coordHalfWidth))
            .coerceAtMost(lngCenter - 10)

        val lngMinX = (lngHeader?.boundingBox?.left?.minus(16) ?: (lngCenter - coordHalfWidth))
            .coerceAtLeast(latMaxX)
        val lngMaxX = (lngHeader?.boundingBox?.right?.plus(16) ?: (lngCenter + coordHalfWidth))
            .coerceAtMost(serviceWord?.boundingBox?.left ?: imgWidth)

        val serviceMinX = serviceWord?.boundingBox?.left?.minus(12) ?: lngMaxX
        val headerBottomY = headerBand.maxOf { it.boundingBox!!.bottom } + 4

        return ColumnBounds(
            dropSeqMaxX = dropSeqMaxX,
            orderMinX = orderMinX,
            orderMaxX = orderMaxX,
            nameMinX = nameMinX,
            nameMaxX = nameMaxX.coerceAtLeast(nameMinX + 40),
            addressMinX = addrMinX,
            addressMaxX = addrMaxX.coerceAtLeast(addrMinX + 40),
            latMinX = latMinX,
            latMaxX = latMaxX.coerceAtLeast(latMinX + 25),
            lngMinX = lngMinX,
            lngMaxX = lngMaxX.coerceAtLeast(lngMinX + 25),
            serviceMinX = serviceMinX,
            headerBottomY = headerBottomY
        )
    }

    private fun estimatePageSlope(elements: List<Text.Element>, cols: ColumnBounds): Float {
        val leftHeader = elements.firstOrNull {
            abs(it.boundingBox!!.centerY() - cols.headerBottomY) <= 70 &&
                it.boundingBox!!.centerX() < cols.orderMaxX
        } ?: return 0f
        val rightHeader = elements.firstOrNull {
            abs(it.boundingBox!!.centerY() - cols.headerBottomY) <= 70 &&
                it.boundingBox!!.centerX() in cols.latMinX..cols.lngMaxX
        } ?: return 0f

        val dx = (rightHeader.boundingBox!!.centerX() - leftHeader.boundingBox!!.centerX()).toFloat()
        if (abs(dx) < 100f) return 0f
        val dy = (rightHeader.boundingBox!!.centerY() - leftHeader.boundingBox!!.centerY()).toFloat()
        return (dy / dx).coerceIn(-0.08f, 0.08f)
    }

    private fun repairAndParseCoordinate(raw: String, isLat: Boolean): Double? {
        var cleaned = raw.trim()
            .replace('O', '0')
            .replace('o', '0')
            .replace('I', '1')
            .replace('l', '1')
            .replace('|', '1')
            .replace(',', '.')
            .replace(" ", "")

        // If OCR missed the decimal dot in a 7-digit coordinate like "2746764" -> "27.46764"
        if (!cleaned.contains('.') && cleaned.matches(Regex("-?\\d{6,8}"))) {
            val neg = cleaned.startsWith("-")
            val digits = cleaned.removePrefix("-")
            if (digits.length >= 6) {
                cleaned = (if (neg) "-" else "") + digits.substring(0, 2) + "." + digits.substring(2)
            }
        }

        val value = cleaned.toDoubleOrNull() ?: return null
        if (abs(value) < 0.01) return null
        return if (isLat) {
            value.takeIf { it in -90.0..90.0 }
        } else {
            value.takeIf { it in -180.0..180.0 }
        }
    }

    private fun enhanceForOcr(source: Bitmap): Bitmap {
        return runCatching {
            val base = if (source.width in 100 until 2200) {
                val scale = 2400f / source.width.toFloat()
                val targetW = 2400
                val targetH = (source.height * scale).toInt().coerceAtLeast(100)
                Bitmap.createScaledBitmap(source, targetW, targetH, true)
            } else {
                source
            }

            val out = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val saturation = ColorMatrix().apply { setSaturation(0f) }
            val contrast = 1.35f
            val translate = (-0.5f * contrast + 0.5f) * 255f
            val contrastMatrix = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            saturation.postConcat(contrastMatrix)
            val paint = Paint().apply {
                isFilterBitmap = true
                colorFilter = ColorMatrixColorFilter(saturation)
            }
            canvas.drawBitmap(base, 0f, 0f, paint)
            if (base !== source) base.recycle()
            out
        }.getOrDefault(source)
    }

    private fun parseGenericBandsFallback(
        elements: List<Text.Element>,
        imgWidth: Int,
        medianHeight: Int
    ): List<ExtractedSheetStop> {
        val rowTolerance = (medianHeight * 0.85f).toInt().coerceIn(14, 38)
        val sortedByY = elements.sortedBy { it.boundingBox!!.centerY() }
        val bands = mutableListOf<MutableList<Text.Element>>()
        for (el in sortedByY) {
            val cy = el.boundingBox!!.centerY()
            val targetBand = bands.lastOrNull()?.let { last ->
                val avgY = last.map { it.boundingBox!!.centerY() }.average()
                if (abs(cy - avgY) <= rowTolerance) last else null
            }
            if (targetBand != null) targetBand.add(el) else bands.add(mutableListOf(el))
        }

        val extracted = mutableListOf<ExtractedSheetStop>()
        for (band in bands) {
            band.sortBy { it.boundingBox!!.left }
            val bandFlat = band.joinToString(" ") { cleanEnglishOnly(it.text) }.trim()
            if (bandFlat.isBlank() || isHeaderOrFooterNoise(bandFlat)) continue

            val coordMatches = COORD_REGEX.findAll(bandFlat)
                .mapNotNull { it.groupValues[1].toDoubleOrNull() }
                .filter { abs(it) <= 180.0 && abs(it) > 0.01 }
                .toList()
            val lat = coordMatches.getOrNull(0)?.takeIf { abs(it) <= 90.0 }
            val lng = coordMatches.getOrNull(1)?.takeIf { abs(it) <= 180.0 }
            val twMatch = TIME_WINDOW_REGEX.find(bandFlat)
            val name = stripNonNameTokens(bandFlat)
            if (lat != null && lng != null && name.isNotBlank()) {
                extracted.add(
                    ExtractedSheetStop(
                        name = name,
                        latitude = lat,
                        longitude = lng,
                        timeWindowStart = twMatch?.groupValues?.getOrNull(1)?.padTimeHhMm(),
                        timeWindowEnd = twMatch?.groupValues?.getOrNull(2)?.padTimeHhMm()
                    )
                )
            }
        }
        return extracted
    }

    private suspend fun recognizeTextSuspend(image: InputImage): Text =
        suspendCancellableCoroutine { cont ->
            latinRecognizer.process(image)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result)
                }
                .addOnFailureListener { e ->
                    if (cont.isActive) cont.resumeWithException(e)
                }
        }

    // ------------------------------------------------------------------------
    // Engine 2: Online Public OCR (Keyless via OCR.space Engine 2 Table Mode)
    // ------------------------------------------------------------------------

    private fun parseWithOnlinePublicOcr(bitmap: Bitmap): List<ExtractedSheetStop> {
        val jpegBytes = compressUnderLimit(bitmap, maxBytes = 900 * 1024)
        val base64Image = "data:image/jpeg;base64," + Base64.encodeToString(jpegBytes, Base64.NO_WRAP)

        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("apikey", "helloworld")
            .addFormDataPart("language", "eng")
            .addFormDataPart("OCREngine", "2")
            .addFormDataPart("isTable", "true")
            .addFormDataPart("scale", "true")
            .addFormDataPart("base64Image", base64Image)
            .build()

        val request = Request.Builder()
            .url("https://api.ocr.space/parse/image")
            .post(requestBody)
            .build()

        visionHttpClient.newCall(request).execute().use { response ->
            val respBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Public OCR error (HTTP ${response.code}). Try Offline OCR or Personal Gemini.")
            }

            val root = json.parseToJsonElement(respBody).jsonObject
            val isErrored = root["IsErroredOnProcessing"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() == true
            if (isErrored) {
                val errDetails = root["ErrorMessage"]?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                    ?.joinToString("; ")
                    ?: root["ErrorDetails"]?.jsonPrimitive?.contentOrNull
                    ?: "Public OCR server busy"
                throw IllegalStateException("Public OCR error: $errDetails")
            }

            val parsedText = root["ParsedResults"]?.jsonArray
                ?.firstOrNull()?.jsonObject
                ?.get("ParsedText")?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException("Public OCR returned no text")

            return parseTabularTextLines(parsedText)
        }
    }

    private fun parseTabularTextLines(parsedText: String): List<ExtractedSheetStop> {
        val rawLines = parsedText.split(Regex("\\r?\\n")).map { it.trim() }.filter { it.isNotBlank() }
        val extracted = mutableListOf<ExtractedSheetStop>()

        for (rawLine in rawLines) {
            val englishLine = cleanEnglishOnly(rawLine.replace('\t', ' '))
            if (englishLine.isBlank() || isHeaderOrFooterNoise(englishLine)) continue

            val cells = rawLine.split('\t').map { cleanEnglishOnly(it) }.filter { it.isNotBlank() }

            // Extract coordinates from the line
            val coordMatches = COORD_REGEX.findAll(englishLine)
                .mapNotNull { it.groupValues[1].toDoubleOrNull() }
                .filter { abs(it) <= 180.0 && abs(it) > 0.01 }
                .toList()

            val lat = coordMatches.getOrNull(0)?.takeIf { abs(it) <= 90.0 }
            val lng = coordMatches.getOrNull(1)?.takeIf { abs(it) <= 180.0 }

            val twMatch = TIME_WINDOW_REGEX.find(englishLine)
            val twStart = twMatch?.groupValues?.getOrNull(1)?.padTimeHhMm()
            val twEnd = twMatch?.groupValues?.getOrNull(2)?.padTimeHhMm()

            val tokens = englishLine.split(Regex("\\s+"))
            val dropSeq = tokens.firstOrNull { it.matches(Regex("\\d{1,3}")) } ?: ""
            val orderNo = tokens.firstOrNull { it.matches(Regex("\\d{7,14}")) } ?: ""

            // Find the longest alphabetic cell (customer name) if tab-separated, else strip numbers/times
            val candidateCellName = cells
                .map { stripNonNameTokens(it) }
                .filter { it.length >= 3 && it.any { c -> c.isLetter() } && !isHeaderOrFooterNoise(it) }
                .maxByOrNull { it.count { ch -> ch.isLetter() } }
                ?: stripNonNameTokens(englishLine)

            val cleanName = candidateCellName
                .replace(Regex("^\\d{1,3}\\s+"), "")
                .replace(Regex("\\s+\\d{1,4}$"), "")
                .trim()

            if (lat != null && lng != null) {
                extracted.add(
                    ExtractedSheetStop(
                        dropSeq = dropSeq,
                        name = cleanName.ifBlank { "Stop #${extracted.size + 1}" },
                        address = "",
                        latitude = lat,
                        longitude = lng,
                        timeWindowStart = twStart,
                        timeWindowEnd = twEnd,
                        orderNo = orderNo
                    )
                )
            } else if (cleanName.length >= 3 && extracted.isNotEmpty() && dropSeq.isBlank() && orderNo.isBlank()) {
                val prev = extracted.last()
                if (!prev.name.contains(cleanName, ignoreCase = true) && prev.name.length < 75) {
                    extracted[extracted.lastIndex] = prev.copy(
                        name = "${prev.name} $cleanName".replace(Regex("\\s+"), " ").trim()
                    )
                }
            }
        }
        return extracted
    }

    private fun compressUnderLimit(source: Bitmap, maxBytes: Int): ByteArray {
        var current = source
        val stream = ByteArrayOutputStream()
        for (quality in listOf(88, 75, 62, 50)) {
            stream.reset()
            current.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            if (stream.size() <= maxBytes) {
                if (current !== source) current.recycle()
                return stream.toByteArray()
            }
        }
        // Downscale once if still > maxBytes
        val scaled = Bitmap.createScaledBitmap(
            source,
            (source.width * 0.7f).toInt().coerceAtLeast(800),
            (source.height * 0.7f).toInt().coerceAtLeast(800),
            true
        )
        stream.reset()
        scaled.compress(Bitmap.CompressFormat.JPEG, 70, stream)
        scaled.recycle()
        return stream.toByteArray()
    }

    // ------------------------------------------------------------------------
    // Engine 3: Online Gemini Vision AI (Few-shot CSV/JSON example, zero silent fallback)
    // ------------------------------------------------------------------------

    private fun parseWithGeminiVision(bitmap: Bitmap, apiKey: String): List<ExtractedSheetStop> {
        val jpegStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, jpegStream)
        val base64Image = Base64.encodeToString(jpegStream.toByteArray(), Base64.NO_WRAP)

        val promptText = """
            Extract EVERY customer delivery row from this delivery sheet image from top to bottom.
            Think of converting this table into Route Pilot CSV format:
            Name;Address;Latitude;Longitude;TimeWindowStart;TimeWindowEnd;DropSeq;OrderNo;Qty

            Example from a bilingual sheet:
            If row shows:
            Drop Seq: 1 | Order No: 34237406426 | Cust. Name: "Saudi Marketing Company FARM #56 / الشركة السعودية للتسويق" | Cust. Address: "شارع الملك عبدالعزيز ..." | Qty: 140 | Latitude: 27.46764 | Longitude: 48.48183 | Service Time: "B = 08:00 - 16:00"
            Output JSON object:
            {"dropSeq":"1","name":"Saudi Marketing Company FARM #56","address":"","latitude":27.46764,"longitude":48.48183,"timeWindowStart":"08:00","timeWindowEnd":"16:00","orderNo":"34237406426","qty":"140"}

            CRITICAL RULES:
            1. ENGLISH ONLY: Completely ignore and remove Arabic or any non-English text. Do NOT translate Arabic. If address is only Arabic, set "address": "".
            2. EXACT NAMES: Copy the exact English customer name including numbers/symbols (e.g. "FARM #56", "#83", "Al-Jazi Abdullah Al-Duwaish Est.").
            3. EXACT COORDINATES: Copy "latitude" and "longitude" digits with 100% accuracy. Never swap or round them. If the sheet has no coordinate columns, set null.
            4. TIME WINDOW: Extract "timeWindowStart" and "timeWindowEnd" in "HH:mm" 24-hour format (e.g. "08:00", "16:00").
            5. NEVER SKIP ROWS: Include every single row visible in the table, even if the same customer appears twice with different Order No.
            Return ONLY a valid JSON array of objects.
        """.trimIndent()

        val payload = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject {
                            put("text", JsonPrimitive(promptText))
                        })
                        add(buildJsonObject {
                            put("inline_data", buildJsonObject {
                                put("mime_type", JsonPrimitive("image/jpeg"))
                                put("data", JsonPrimitive(base64Image))
                            })
                        })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("responseMimeType", JsonPrimitive("application/json"))
                put("temperature", JsonPrimitive(0.0))
            })
        }

        val discoveredModels = discoverAvailableGeminiModels(apiKey)
        val fallbackDefaults = listOf(
            "gemini-2.5-flash",
            "gemini-2.5-pro",
            "gemini-2.0-flash",
            "gemini-1.5-flash"
        )
        val modelsToTry = (discoveredModels + fallbackDefaults).distinct()
        var lastError: String? = null

        for (model in modelsToTry) {
            val cleanModel = model.removePrefix("models/")
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent?key=$apiKey"
            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder().url(url).post(body).build()

            visionHttpClient.newCall(request).execute().use { response ->
                val respBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = runCatching {
                        json.parseToJsonElement(respBody).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                    }.getOrNull() ?: "HTTP ${response.code}"
                    lastError = errMsg
                    val isRetryableModelError = response.code in listOf(400, 404, 410, 429, 500, 503) ||
                        errMsg.contains("no longer available", ignoreCase = true) ||
                        errMsg.contains("not found", ignoreCase = true) ||
                        errMsg.contains("not supported", ignoreCase = true) ||
                        errMsg.contains("deprecated", ignoreCase = true) ||
                        errMsg.contains("high demand", ignoreCase = true) ||
                        errMsg.contains("overloaded", ignoreCase = true) ||
                        errMsg.contains("unavailable", ignoreCase = true) ||
                        errMsg.contains("quota", ignoreCase = true)
                    if (!isRetryableModelError) {
                        throw IllegalStateException("Gemini AI error: $errMsg")
                    }
                    return@use
                }

                val root = json.parseToJsonElement(respBody).jsonObject
                val textContent = root["candidates"]?.jsonArray
                    ?.firstOrNull()?.jsonObject
                    ?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray
                    ?.firstOrNull()?.jsonObject
                    ?.get("text")?.jsonPrimitive?.contentOrNull
                    ?: throw IllegalStateException("Gemini AI returned empty response")

                val cleanedJson = textContent
                    .removePrefix("```json")
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()

                val element = json.parseToJsonElement(cleanedJson)
                val array: JsonArray = when (element) {
                    is JsonArray -> element
                    is JsonObject -> element["stops"]?.jsonArray ?: return emptyList()
                    else -> return emptyList()
                }

                return array.mapNotNull { item ->
                    val obj = item.jsonObject
                    val name = cleanEnglishOnly(obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty())
                    if (name.isBlank()) return@mapNotNull null
                    val address = cleanEnglishOnly(obj["address"]?.jsonPrimitive?.contentOrNull.orEmpty())
                    val lat = obj["latitude"]?.jsonPrimitive?.doubleOrNull
                    val lng = obj["longitude"]?.jsonPrimitive?.doubleOrNull
                    val dropSeq = obj["dropSeq"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
                    val twStart = obj["timeWindowStart"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }
                    val twEnd = obj["timeWindowEnd"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }
                    val orderNo = obj["orderNo"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
                    val qty = obj["qty"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()

                    ExtractedSheetStop(
                        dropSeq = dropSeq,
                        name = name,
                        address = address,
                        latitude = lat,
                        longitude = lng,
                        timeWindowStart = twStart,
                        timeWindowEnd = twEnd,
                        orderNo = orderNo,
                        qty = qty
                    )
                }
            }
        }

        throw IllegalStateException("Gemini AI error: ${lastError ?: "Model unavailable"}")
    }

    /**
     * Queries the Gemini API /v1beta/models endpoint for the user's API key and returns
     * available multimodal generateContent models sorted by preference (latest Flash -> Pro -> other Gemini).
     */
    private fun discoverAvailableGeminiModels(apiKey: String): List<String> {
        return runCatching {
            val url = "https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey"
            val request = Request.Builder().url(url).get().build()
            baseOkHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val body = response.body?.string() ?: return@use emptyList()
                val modelsArr = json.parseToJsonElement(body).jsonObject["models"]?.jsonArray
                    ?: return@use emptyList()

                val candidates = modelsArr.mapNotNull { el ->
                    val obj = el.jsonObject
                    val name = obj["name"]?.jsonPrimitive?.contentOrNull?.removePrefix("models/") ?: return@mapNotNull null
                    val methods = obj["supportedGenerationMethods"]?.jsonArray
                        ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                        .orEmpty()
                    if ("generateContent" !in methods) return@mapNotNull null
                    val lower = name.lowercase()
                    if (!lower.startsWith("gemini-")) return@mapNotNull null
                    if (lower.contains("embedding") || lower.contains("tts") ||
                        lower.contains("imagen") || lower.contains("veo") ||
                        lower.contains("live") || lower.contains("audio") ||
                        lower.contains("robotics")
                    ) return@mapNotNull null
                    name
                }

                // Rank: prefer latest Flash (non-lite), then Flash-lite, then Pro, then newest version
                candidates.sortedWith(
                    compareBy<String>(
                        { name ->
                            val l = name.lowercase()
                            when {
                                l.contains("flash") && !l.contains("lite") && !l.contains("image") -> 0
                                l.contains("pro") -> 1
                                l.contains("flash") -> 2
                                else -> 3
                            }
                        },
                        { name ->
                            // Prefer higher major/minor version numbers (e.g. 3.x > 2.5 > 2.0 > 1.5)
                            val ver = Regex("gemini-(\\d+(?:\\.\\d+)?)").find(name.lowercase())
                                ?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 0.0
                            -ver
                        },
                        { name ->
                            // Prefer stable over preview/exp when same tier & version
                            if (name.contains("exp") || name.contains("preview")) 1 else 0
                        }
                    )
                )
            }
        }.getOrDefault(emptyList())
    }

    // ------------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------------

    private fun cleanEnglishOnly(input: String): String {
        val ascii = input.replace(Regex("[^\\x20-\\x7E]"), " ")
        return ascii
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('/', '|', '-', ':', ';')
            .trim()
    }

    private fun stripNonNameTokens(text: String): String {
        return text
            .replace(COORD_REGEX, " ")
            .replace(TIME_WINDOW_REGEX, " ")
            .replace(Regex("\\b\\d{7,15}\\b"), " ")
            .replace(Regex("\\b(Yes|No|NULL|Y/N)\\b", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('/', '|', '-', ':', ';')
            .trim()
    }

    private fun isHeaderOrFooterNoise(text: String): Boolean {
        val lower = text.lowercase()
        val noiseKeywords = listOf(
            "drop seq", "order no", "cust. code", "cust code", "cust. name", "cust name",
            "cust. address", "cust address", "service time", "delivery_not", "delivery notes",
            "latitude", "longitude", "ps route", "staged (y/n)", "order load out",
            "printing date", "printed time", "page ", "al jomaih", "driver id", "trip no", "trip date"
        )
        return noiseKeywords.any { lower.contains(it) }
    }

    private fun String.padTimeHhMm(): String? {
        val parts = trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull()?.coerceIn(0, 23) ?: return null
        val m = parts[1].toIntOrNull()?.coerceIn(0, 59) ?: return null
        return "%02d:%02d".format(h, m)
    }

    private fun loadNormalizedBitmap(uri: Uri, maxDimension: Int = 2800): Bitmap? {
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > maxDimension) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null

            val rotation = context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f

            if (rotation == 0f) {
                rawBitmap
            } else {
                val matrix = Matrix().apply { postRotate(rotation) }
                Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
            }
        }.getOrNull()
    }

    companion object {
        private val COORD_REGEX = Regex("(-?\\d{1,3}\\.\\d{3,8})")
        private val TIME_WINDOW_REGEX = Regex("(\\d{1,2}:\\d{2})\\s*[-–]\\s*(\\d{1,2}:\\d{2})")
    }
}
