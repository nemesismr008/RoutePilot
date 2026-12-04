package com.routepilot.app.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.routepilot.app.data.local.entity.VisitRecordEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportGenerator {

    fun generateVisitReportPdf(
        context: Context,
        reportTitle: String,
        records: List<VisitRecordEntity>,
        totalCollected: Double
    ): File? {
        return runCatching {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 dimensions in pt
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.parseColor("#1976D2")
                textSize = 18f
                isFakeBoldText = true
                isAntiAlias = true
            }

            val headerPaint = Paint().apply {
                color = Color.DKGRAY
                textSize = 11f
                isFakeBoldText = true
                isAntiAlias = true
            }

            val bodyPaint = Paint().apply {
                color = Color.BLACK
                textSize = 10f
                isAntiAlias = true
            }

            val subPaint = Paint().apply {
                color = Color.GRAY
                textSize = 9f
                isAntiAlias = true
            }

            val linePaint = Paint().apply {
                color = Color.LTGRAY
                strokeWidth = 1f
            }

            var y = 50f

            // Title
            canvas.drawText("Route Pilot - Delivery Report", 40f, y, titlePaint)
            y += 20f

            // Metadata
            val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
            canvas.drawText("Generated: $dateStr • Filter: $reportTitle", 40f, y, subPaint)
            y += 15f
            canvas.drawText("Total Records: ${records.size} • Total Amount Collected: $totalCollected SAR", 40f, y, headerPaint)
            y += 20f

            canvas.drawLine(40f, y, 555f, y, linePaint)
            y += 20f

            // Table Header
            canvas.drawText("#", 40f, y, headerPaint)
            canvas.drawText("Stop / Customer", 65f, y, headerPaint)
            canvas.drawText("Status", 270f, y, headerPaint)
            canvas.drawText("Collected", 350f, y, headerPaint)
            canvas.drawText("Date & Time", 440f, y, headerPaint)
            y += 12f
            canvas.drawLine(40f, y, 555f, y, linePaint)
            y += 18f

            // Table Rows (up to 30 items per page for clean fit)
            val rows = records.take(30)
            rows.forEachIndexed { idx, record ->
                val timeStr = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(record.timestampMillis))
                canvas.drawText("${idx + 1}", 40f, y, bodyPaint)
                canvas.drawText(record.stopName.take(30), 65f, y, bodyPaint)
                canvas.drawText(record.status.label, 270f, y, bodyPaint)
                canvas.drawText("${record.collectedAmount} SAR", 350f, y, bodyPaint)
                canvas.drawText(timeStr, 440f, y, subPaint)

                // Subtitle address
                if (record.address.isNotBlank()) {
                    y += 12f
                    canvas.drawText(record.address.take(45), 65f, y, subPaint)
                }

                y += 18f
                if (y > 780f) return@forEachIndexed
            }

            y = 810f
            canvas.drawLine(40f, y, 555f, y, linePaint)
            y += 15f
            canvas.drawText("Route Pilot • Clean Autonomous Delivery Navigation Engine", 40f, y, subPaint)

            doc.finishPage(page)

            val file = File(context.cacheDir, "route_pilot_report_${System.currentTimeMillis()}.pdf")
            FileOutputStream(file).use { out ->
                doc.writeTo(out)
            }
            doc.close()
            file
        }.getOrNull()
    }
}
