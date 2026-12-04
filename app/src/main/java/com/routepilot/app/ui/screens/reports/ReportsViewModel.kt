package com.routepilot.app.ui.screens.reports

import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintManager
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.routepilot.app.data.local.entity.VisitRecordEntity
import com.routepilot.app.data.model.StopStatus
import com.routepilot.app.data.repository.RoutePilotRepository
import com.routepilot.app.util.PdfReportGenerator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import javax.inject.Inject

enum class DateFilterRange(val label: String) {
    TODAY("Today"),
    LAST_7_DAYS("Last 7 Days"),
    LAST_30_DAYS("Last 30 Days"),
    ALL_TIME("All Time")
}

@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val repository: RoutePilotRepository
) : ViewModel() {

    private val _dateRange = MutableStateFlow(DateFilterRange.ALL_TIME)
    val dateRange: StateFlow<DateFilterRange> = _dateRange.asStateFlow()

    private val _statusFilter = MutableStateFlow<StopStatus?>(null)
    val statusFilter: StateFlow<StopStatus?> = _statusFilter.asStateFlow()

    private val _userMessage = MutableStateFlow<String?>(null)
    val userMessage: StateFlow<String?> = _userMessage.asStateFlow()

    val filteredRecords: StateFlow<List<VisitRecordEntity>> = combine(
        repository.observeAllVisitRecords(),
        _dateRange,
        _statusFilter
    ) { records, range, status ->
        val now = System.currentTimeMillis()
        val startMillis = when (range) {
            DateFilterRange.TODAY -> now - TimeUnit.DAYS.toMillis(1)
            DateFilterRange.LAST_7_DAYS -> now - TimeUnit.DAYS.toMillis(7)
            DateFilterRange.LAST_30_DAYS -> now - TimeUnit.DAYS.toMillis(30)
            DateFilterRange.ALL_TIME -> 0L
        }

        records.filter { record ->
            val inTime = record.timestampMillis >= startMillis
            val inStatus = status == null || record.status == status
            inTime && inStatus
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setDateRange(range: DateFilterRange) {
        _dateRange.value = range
    }

    fun setStatusFilter(status: StopStatus?) {
        _statusFilter.value = status
    }

    fun exportPdf(context: Context) {
        val records = filteredRecords.value
        if (records.isEmpty()) {
            _userMessage.value = "No records to export"
            return
        }
        val totalCollected = records.sumOf { it.collectedAmount }
        val pdfFile = PdfReportGenerator.generateVisitReportPdf(
            context = context,
            reportTitle = _dateRange.value.label,
            records = records,
            totalCollected = totalCollected
        )

        if (pdfFile != null) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Route Pilot Delivery Report - ${_dateRange.value.label}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share PDF Report").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } else {
            _userMessage.value = "Failed to generate PDF"
        }
    }

    fun exportCsv(context: Context) {
        val records = filteredRecords.value
        if (records.isEmpty()) {
            _userMessage.value = "No records to export"
            return
        }

        runCatching {
            val file = File(context.cacheDir, "route_pilot_records_${System.currentTimeMillis()}.csv")
            FileOutputStream(file).use { out ->
                val header = "Index;StopName;Address;Status;CollectedAmount;PlannedAmount;Timestamp;Notes\n"
                out.write(header.toByteArray())
                records.forEachIndexed { idx, r ->
                    val line = "${idx + 1};\"${r.stopName}\";\"${r.address}\";${r.status.label};${r.collectedAmount};${r.plannedAmount};${r.timestampMillis};\"${r.notes}\"\n"
                    out.write(line.toByteArray())
                }
            }

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Route Pilot CSV Report")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share CSV Report").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }.onFailure {
            _userMessage.value = "Failed to export CSV"
        }
    }

    fun clearUserMessage() {
        _userMessage.value = null
    }
}
