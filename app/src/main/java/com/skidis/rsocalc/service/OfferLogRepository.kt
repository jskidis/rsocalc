package com.skidis.rsocalc.service

import android.content.Context
import com.skidis.rsocalc.domain.OfferRecord
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class OfferLogRepository(private val context: Context) {

    data class LastOfferSummary(
        val capturedAtLocal: String,
        val upfrontFare: Double,
        val todayCount: Int
    )

    private val lock = Any()
    private val logsDir: File
        get() {
            val baseDir = context.getExternalFilesDir(null) ?: context.filesDir
            return File(baseDir, "offer_logs").apply { mkdirs() }
        }

    private val workingDateString: String
        get() = currentWorkingDate().format(DateTimeFormatter.ISO_LOCAL_DATE)

    private fun csvFileFor(workDay: String): File =
        File(logsDir, "lyft_offers_$workDay.csv")

    private fun rawDumpFileFor(workDay: String): File =
        File(logsDir, "lyft_raw_nodes_$workDay.jsonl")

    private val dailyCsvFile: File
        get() = csvFileFor(workingDateString)

    private val rawDumpFile: File
        get() = rawDumpFileFor(workingDateString)

    fun currentWorkingDate(
        now: LocalDateTime = LocalDateTime.now(ZoneId.systemDefault())
    ): LocalDate = now.minusHours(WORK_DAY_CUTOFF_HOUR).toLocalDate()

    private fun currentLocalTimestamp(): String =
        OffsetDateTime.now(ZoneId.systemDefault()).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

    fun appendOffer(offer: OfferRecord) {
        synchronized(lock) {
            val workDay = workingDateString
            val file = csvFileFor(workDay)
            val writeHeader = !file.exists() || file.length() == 0L
            file.appendText(
                buildString {
                    if (writeHeader) {
                        appendLine(CSV_HEADER)
                    }
                    appendLine(offer.toCsvRow(workDay))
                }
            )
        }
    }

    fun appendRawDebug(reason: String, nodes: List<String>) {
        synchronized(lock) {
            val workDay = workingDateString
            val ts = currentLocalTimestamp()
            val escapedNodes = nodes.joinToString(",") { "\"${escapeJson(it)}\"" }
            val line = "{\"ts\":\"$ts\",\"work_day\":\"$workDay\",\"reason\":\"${escapeJson(reason)}\",\"nodes\":[$escapedNodes]}"
            rawDumpFileFor(workDay).appendText(line + "\n")
        }
    }

    fun getTodayCsvFile(): File? = dailyCsvFile.takeIf { it.exists() && it.length() > 0L }

    fun getTodayOfferCount(): Int {
        return readFileLinesDropFirst(getTodayCsvFile()).size
    }

    fun getLastOfferSummary(): LastOfferSummary? {
        val lines = synchronized(lock) {
            readFileLinesDropFirst(getTodayCsvFile())
        }
        if (lines.isEmpty()) return null

        val cols = parseCsvLine(lines.last())
        if (cols.size < 5) return null

        val fare = cols[4].toDoubleOrNull() ?: return null
        return LastOfferSummary(
            capturedAtLocal = cols[1],
            upfrontFare = fare,
            todayCount = lines.size
        )
    }

    fun getRecentOffers(limit: Int = 20): List<String> {
        return readFileLinesDropFirst(getTodayCsvFile()).takeLast(limit).reversed()
    }

    fun clearTodayLogs() {
        synchronized(lock) {
            if (dailyCsvFile.exists()) dailyCsvFile.delete()
            if (rawDumpFile.exists()) rawDumpFile.delete()
        }
    }

    private fun readFileLinesDropFirst (file: File?): List<String> {
        return if (file == null) emptyList()
        else {
           val lines = file.readLines()
           if (lines.size <= 1) emptyList()
           else lines.drop(1)
        }
    }


    private fun OfferRecord.toCsvRow(workDay: String): String {
        return listOf(
            id,
            capturedAt,
            workDay,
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

    private fun parseCsvLine(line: String): List<String> {
        val result = ArrayList<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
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
            "id,captured_at_local,work_day,service_tier,upfront_fare,bonus_amount,bonus_type," +
                "pickup_min,pickup_mi,pickup_address,trip_min,trip_mi,dropoff_address," +
                "total_min,total_mi,eff_hourly_rate,dollars_per_total_mi," +
                "passenger_rating,stop_count,is_scheduled,is_ride_switch"
    }
}