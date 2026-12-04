package com.routepilot.app.domain.importer

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.routepilot.app.data.local.entity.StopEntity
import com.routepilot.app.domain.geocoding.PhotonNominatimGeocoder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStreamReader
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton

enum class ImportFormat(val label: String, val extension: String) {
    KML("KML", "kml"),
    GPX("GPX", "gpx"),
    CSV("CSV", "csv"),
    EXCEL("Excel", "xlsx"),
    GOOGLE_MAPS("Google Maps", "json")
}

data class ImportedStopDraft(
    val name: String,
    val address: String = "",
    val latitude: Double,
    val longitude: Double,
    val phone: String = "",
    val groupName: String = "",
    val notes: String = ""
) {
    fun toStopEntity(routeId: Long, country: String, countryCode: String): StopEntity {
        return StopEntity(
            routeId = routeId,
            orderIndex = 0,
            name = name.ifBlank { address.ifBlank { "Stop ($latitude, $longitude)" } },
            address = address,
            country = country,
            countryCode = countryCode,
            latitude = latitude,
            longitude = longitude,
            phone = phone,
            groupName = groupName,
            notes = notes
        )
    }
}

@Singleton
class StopFileImporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val geocoder: PhotonNominatimGeocoder
) {
    companion object {
        // Exact sample CSV format specified by user
        val SAMPLE_CSV_CONTENT: String = """
            Name;Address;Latitude;Longitude;Phone;Group;Notes
            Central Park;NY 10024 New York;40.783372;-73.965366;;;Note-1
            Time Square;22 Clifton Country Rd Clifton Park NY 12065;40.757942;-73.985556;;;
        """.trimIndent() + "\n"
    }

    suspend fun importFromUri(
        uri: Uri,
        formatHint: ImportFormat
    ): List<ImportedStopDraft> = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return@withContext emptyList()
        importFromBytes(bytes, formatHint)
    }

    suspend fun importFromBytes(
        bytes: ByteArray,
        formatHint: ImportFormat
    ): List<ImportedStopDraft> = withContext(Dispatchers.IO) {
        // Auto-detect ZIP-based XLSX or KMZ
        val isZip = bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte()

        when {
            formatHint == ImportFormat.EXCEL && isZip -> parseXlsxBytes(bytes)
            formatHint == ImportFormat.KML && isZip -> parseKmzBytes(bytes)
            formatHint == ImportFormat.KML -> parseKmlText(bytes.decodeToString())
            formatHint == ImportFormat.GPX -> parseGpxText(bytes.decodeToString())
            formatHint == ImportFormat.GOOGLE_MAPS -> parseGoogleMapsText(bytes.decodeToString())
            else -> {
                val text = bytes.decodeToString()
                when {
                    text.trimStart().startsWith("<?xml") && text.contains("<kml", ignoreCase = true) ->
                        parseKmlText(text)
                    text.trimStart().startsWith("<?xml") && text.contains("<gpx", ignoreCase = true) ->
                        parseGpxText(text)
                    else -> parseCsvOrTsvText(text)
                }
            }
        }
    }

    /**
     * Parses semicolon-delimited (`Name;Address;Latitude;Longitude;Phone;Group;Notes`),
     * comma-delimited, or tab-delimited CSV files.
     */
    fun parseCsvOrTsvText(rawText: String): List<ImportedStopDraft> {
        val lines = rawText
            .replace("\uFEFF", "")
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()

        val firstLine = lines.first()
        val delimiter = when {
            firstLine.count { it == ';' } >= 2 -> ';'
            firstLine.count { it == '\t' } >= 2 -> '\t'
            else -> ','
        }

        val headerTokens = splitCsvLine(firstLine, delimiter).map { it.trim().lowercase(Locale.ROOT) }
        val hasHeader = headerTokens.any {
            it in setOf("name", "stop name", "title", "latitude", "lat", "longitude", "lon", "lng", "address")
        }

        val nameIdx = headerTokens.indexOfFirst { it in setOf("name", "stop name", "title", "stop") }.takeIf { it >= 0 } ?: 0
        val addrIdx = headerTokens.indexOfFirst { it in setOf("address", "street", "location") }.takeIf { it >= 0 } ?: 1
        val latIdx = headerTokens.indexOfFirst { it in setOf("latitude", "lat", "y") }.takeIf { it >= 0 } ?: 2
        val lngIdx = headerTokens.indexOfFirst { it in setOf("longitude", "lon", "lng", "x") }.takeIf { it >= 0 } ?: 3
        val phoneIdx = headerTokens.indexOfFirst { it in setOf("phone", "tel", "mobile") }.takeIf { it >= 0 } ?: 4
        val groupIdx = headerTokens.indexOfFirst { it in setOf("group", "category", "zone") }.takeIf { it >= 0 } ?: 5
        val notesIdx = headerTokens.indexOfFirst { it in setOf("notes", "note", "comment", "description") }.takeIf { it >= 0 } ?: 6

        val dataLines = if (hasHeader) lines.drop(1) else lines
        val results = mutableListOf<ImportedStopDraft>()

        dataLines.forEachIndexed { idx, line ->
            val cols = splitCsvLine(line, delimiter)
            val lat = cols.getOrNull(latIdx)?.replace(',', '.')?.trim()?.toDoubleOrNull()
            val lng = cols.getOrNull(lngIdx)?.replace(',', '.')?.trim()?.toDoubleOrNull()
            if (lat != null && lng != null && lat in -90.0..90.0 && lng in -180.0..180.0) {
                val name = cols.getOrNull(nameIdx)?.trim().orEmpty()
                val address = cols.getOrNull(addrIdx)?.trim().orEmpty()
                val phone = cols.getOrNull(phoneIdx)?.trim().orEmpty()
                val group = cols.getOrNull(groupIdx)?.trim().orEmpty()
                val notes = cols.getOrNull(notesIdx)?.trim().orEmpty()
                results.add(
                    ImportedStopDraft(
                        name = name.ifBlank { address.ifBlank { "Stop ${idx + 1}" } },
                        address = address,
                        latitude = lat,
                        longitude = lng,
                        phone = phone,
                        groupName = group,
                        notes = notes
                    )
                )
            }
        }
        return results
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val tokens = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                c == delimiter && !inQuotes -> {
                    tokens.add(sb.toString())
                    sb.clear()
                }
                else -> sb.append(c)
            }
            i++
        }
        tokens.add(sb.toString())
        return tokens
    }

    /**
     * Parses KML (`<Placemark>` with `<name>`, `<description>`, `<Point><coordinates>lon,lat</coordinates></Point>`).
     */
    fun parseKmlText(xmlText: String): List<ImportedStopDraft> {
        val results = mutableListOf<ImportedStopDraft>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(BufferedReader(InputStreamReader(ByteArrayInputStream(xmlText.toByteArray()))))
            var eventType = parser.eventType
            var inPlacemark = false
            var currentTag = ""
            var name = ""
            var desc = ""
            var address = ""
            var coordsText = ""

            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        currentTag = parser.name.lowercase(Locale.ROOT)
                        if (currentTag == "placemark") {
                            inPlacemark = true
                            name = ""
                            desc = ""
                            address = ""
                            coordsText = ""
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (inPlacemark) {
                            val text = parser.text?.trim().orEmpty()
                            if (text.isNotEmpty()) {
                                when (currentTag) {
                                    "name" -> if (name.isEmpty()) name = text
                                    "description" -> desc = text
                                    "address" -> address = text
                                    "coordinates" -> coordsText = text
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val tag = parser.name.lowercase(Locale.ROOT)
                        if (tag == "placemark" && inPlacemark) {
                            inPlacemark = false
                            val firstCoordTuple = coordsText.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
                            val parts = firstCoordTuple.split(",")
                            val lon = parts.getOrNull(0)?.toDoubleOrNull()
                            val lat = parts.getOrNull(1)?.toDoubleOrNull()
                            if (lat != null && lon != null) {
                                results.add(
                                    ImportedStopDraft(
                                        name = name.ifBlank { "KML Stop ${results.size + 1}" },
                                        address = address,
                                        latitude = lat,
                                        longitude = lon,
                                        notes = desc
                                    )
                                )
                            }
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
        }
        return results
    }

    private fun parseKmzBytes(bytes: ByteArray): List<ImportedStopDraft> {
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name.endsWith(".kml", ignoreCase = true)) {
                        val kmlText = zis.readBytes().decodeToString()
                        return parseKmlText(kmlText)
                    }
                    entry = zis.nextEntry
                }
            }
        }
        return emptyList()
    }

    /**
     * Parses GPX (`<wpt lat="..." lon="...">`, `<rtept>`, `<trkpt>`).
     */
    fun parseGpxText(xmlText: String): List<ImportedStopDraft> {
        val results = mutableListOf<ImportedStopDraft>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(BufferedReader(InputStreamReader(ByteArrayInputStream(xmlText.toByteArray()))))
            var eventType = parser.eventType
            var inPoint = false
            var currentTag = ""
            var lat: Double? = null
            var lon: Double? = null
            var name = ""
            var desc = ""

            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        currentTag = parser.name.lowercase(Locale.ROOT)
                        if (currentTag in setOf("wpt", "rtept", "trkpt")) {
                            inPoint = true
                            lat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull()
                            lon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull()
                            name = ""
                            desc = ""
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (inPoint) {
                            val t = parser.text?.trim().orEmpty()
                            if (t.isNotEmpty()) {
                                when (currentTag) {
                                    "name" -> name = t
                                    "desc", "cmt" -> desc = t
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val tag = parser.name.lowercase(Locale.ROOT)
                        if (tag in setOf("wpt", "rtept", "trkpt") && inPoint) {
                            inPoint = false
                            val la = lat
                            val lo = lon
                            if (la != null && lo != null) {
                                results.add(
                                    ImportedStopDraft(
                                        name = name.ifBlank { "GPX Waypoint ${results.size + 1}" },
                                        latitude = la,
                                        longitude = lo,
                                        notes = desc
                                    )
                                )
                            }
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
        }
        return results
    }

    /**
     * Parses OpenXML `.xlsx` files by extracting `xl/sharedStrings.xml` and `xl/worksheets/sheet1.xml`.
     */
    private fun parseXlsxBytes(bytes: ByteArray): List<ImportedStopDraft> {
        val sharedStrings = mutableListOf<String>()
        var sheetXml = ""
        runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    when {
                        entry.name.equals("xl/sharedStrings.xml", ignoreCase = true) -> {
                            val xml = zis.readBytes().decodeToString()
                            val parser = Xml.newPullParser()
                            parser.setInput(BufferedReader(InputStreamReader(ByteArrayInputStream(xml.toByteArray()))))
                            var ev = parser.eventType
                            var inT = false
                            val sb = StringBuilder()
                            while (ev != XmlPullParser.END_DOCUMENT) {
                                when (ev) {
                                    XmlPullParser.START_TAG -> if (parser.name == "t") inT = true
                                    XmlPullParser.TEXT -> if (inT) sb.append(parser.text.orEmpty())
                                    XmlPullParser.END_TAG -> {
                                        if (parser.name == "t") inT = false
                                        if (parser.name == "si") {
                                            sharedStrings.add(sb.toString())
                                            sb.clear()
                                        }
                                    }
                                }
                                ev = parser.next()
                            }
                        }
                        entry.name.startsWith("xl/worksheets/sheet1", ignoreCase = true) -> {
                            sheetXml = zis.readBytes().decodeToString()
                        }
                    }
                    entry = zis.nextEntry
                }
            }
        }
        if (sheetXml.isBlank()) return emptyList()

        val rows = mutableListOf<List<String>>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(BufferedReader(InputStreamReader(ByteArrayInputStream(sheetXml.toByteArray()))))
            var ev = parser.eventType
            var currentRow = mutableListOf<String>()
            var cellType = ""
            var inV = false
            var cellValue = ""
            while (ev != XmlPullParser.END_DOCUMENT) {
                when (ev) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name) {
                            "row" -> currentRow = mutableListOf()
                            "c" -> {
                                cellType = parser.getAttributeValue(null, "t").orEmpty()
                                cellValue = ""
                            }
                            "v", "t" -> inV = true
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (inV) cellValue += parser.text.orEmpty()
                    }
                    XmlPullParser.END_TAG -> {
                        when (parser.name) {
                            "v", "t" -> inV = false
                            "c" -> {
                                val resolved = if (cellType == "s") {
                                    val idx = cellValue.trim().toIntOrNull()
                                    if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else cellValue
                                } else {
                                    cellValue
                                }
                                currentRow.add(resolved.trim())
                            }
                            "row" -> if (currentRow.isNotEmpty()) rows.add(currentRow)
                        }
                    }
                }
                ev = parser.next()
            }
        }
        val syntheticCsv = rows.joinToString("\n") { row -> row.joinToString(";") }
        return parseCsvOrTsvText(syntheticCsv)
    }

    /**
     * Parses Google Maps Starred GeoJSON / Takeout JSON or multi-line Google Maps links / coordinates.
     */
    fun parseGoogleMapsText(rawText: String): List<ImportedStopDraft> {
        val results = mutableListOf<ImportedStopDraft>()
        // Check if GeoJSON / JSON with "coordinates": [lon, lat]
        val geoJsonFeatureRegex = Regex(
            """"coordinates"\s*:\s*\[\s*(-?\d+\.\d+)\s*,\s*(-?\d+\.\d+)\s*]""",
            RegexOption.DOT_MATCHES_ALL
        )
        val titleRegex = Regex(""""(?:Title|name|title)"\s*:\s*"([^"]+)"""")
        val titles = titleRegex.findAll(rawText).map { it.groupValues[1] }.toList()
        val coordMatches = geoJsonFeatureRegex.findAll(rawText).toList()

        if (coordMatches.isNotEmpty()) {
            coordMatches.forEachIndexed { index, match ->
                val lon = match.groupValues[1].toDoubleOrNull()
                val lat = match.groupValues[2].toDoubleOrNull()
                if (lat != null && lon != null && (lat != 0.0 || lon != 0.0)) {
                    results.add(
                        ImportedStopDraft(
                            name = titles.getOrNull(index) ?: "Starred Place ${index + 1}",
                            latitude = lat,
                            longitude = lon,
                            groupName = "Google Maps Starred"
                        )
                    )
                }
            }
            if (results.isNotEmpty()) return results
        }

        // Otherwise parse line-by-line URLs, geo: URIs, or CSV
        rawText.lines().forEachIndexed { idx, line ->
            geocoder.parseCoordinatesFromText(line)?.let { (lat, lng) ->
                results.add(
                    ImportedStopDraft(
                        name = "Google Maps Pin ${idx + 1}",
                        address = line.trim(),
                        latitude = lat,
                        longitude = lng
                    )
                )
            }
        }
        return if (results.isNotEmpty()) results else parseCsvOrTsvText(rawText)
    }
}
