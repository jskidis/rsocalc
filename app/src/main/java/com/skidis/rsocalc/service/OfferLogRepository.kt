package com.skidis.rsocalc.service

import android.content.Context
import com.skidis.rsocalc.domain.OfferRecord
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class OfferLogRepository(private val context: Context) {

    private val lock = Any()
    private val logsDir: File
        get() {
            val baseDir = context.getExternalFilesDir(null) ?: context.filesDir
            return File(baseDir, "offer_logs").apply { mkdirs() }
        }

    private val workingDateString: String
        get() = currentWorkingDate().format(DateTimeFormatter.ISO_LOCAL_DATE)

    private val dailyCsvFile: File
        get() = File(logsDir, "lyft_offers_$workingDateString.csv")

    private val rawDumpFile: File
        get() = File(logsDir, "lyft_raw_nodes_$workingDateString.jsonl")

    fun currentWorkingDate(
        now: LocalDateTime = LocalDateTime.now(ZoneId.systemDefault())
    ): LocalDate = now.minusHours(WORK_DAY_CUTOFF_HOUR).toLocalDate()

    fun appendOffer(offer: OfferRecord) {
        synchronized(lock) {
            val file = dailyCsvFile
            val writeHeader = !file.exists() || file.length() == 0L
            file.appendText(
                buildString {
                    if (writeHeader) {
                        appendLine(CSV_HEADER)
                    }
                    appendLine(offer.toCsvRow())
                }
            )
        }
    }

    fun appendRawDebug(reason: String, nodes: List<String>) {
        synchronized(lock) {
            val escapedNodes = nodes.joinToString(",") { "\"${escapeJson(it)}\"" }
            val line = "{\"ts\":\"${Instant.now()}\",\"reason\":\"${escapeJson(reason)}\",\"nodes\":[$escapedNodes]}"
            rawDumpFile.appendText(line + "\n")
        }
    }

    fun getTodayCsvFile(): File? = dailyCsvFile.takeIf { it.exists() && it.length() > 0L }

    fun getTodayOfferCount(): Int {
        val file = getTodayCsvFile() ?: return 0
        return (file.readLines().size - 1).coerceAtLeast(0)
    }

    fun getRecentOffers(limit: Int = 20): List<String> {
        val file = getTodayCsvFile() ?: return emptyList()
        val lines = file.readLines()
        if (lines.size <= 1) return emptyList()
        return lines.drop(1).takeLast(limit).reversed()
    }

    fun clearTodayLogs() {
        synchronized(lock) {
            if (dailyCsvFile.exists()) dailyCsvFile.delete()
            if (rawDumpFile.exists()) rawDumpFile.delete()
        }
    }

    private fun OfferRecord.toCsvRow(): String {
        return listOf(
            id,
            capturedAtUtc,
            serviceTier,
            "%.2f".format(upfrontFare),
            "%.2f".format(bonusAmount),
            bonusType.orEmpty(),
            pickupMinutes.toString(),
            "%.2f".format(pickupMiles),
            pickupAddress,
            tripMinutes.toString(),
            "%.2f".format(tripMiles),
            dropoffAddress,
            totalMinutes.toString(),
            "%.2f".format(totalMiles),
            "%.2f".format(effectiveHourlyRate),
            "%.2f".format(dollarsPerTotalMile),
            passengerRating.displayValue,
            stopCount.toString(),
            isScheduled.toString(),
            isRideSwitch.toString()
        ).joinToString(",") { escapeCsv(it) }
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private fun escapeJson(value: String): String {
        return value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
    }

    companion object {
        private const val WORK_DAY_CUTOFF_HOUR = 5L

        private const val CSV_HEADER =
            "id,captured_at_utc,service_tier,upfront_fare,bonus_amount,bonus_type," +
                "pickup_min,pickup_mi,pickup_address,trip_min,trip_mi,dropoff_address," +
                "total_min,total_mi,eff_hourly_rate,dollars_per_total_mi," +
                "passenger_rating,stop_count,is_scheduled,is_ride_switch"
    }
}