package com.skidis.rsocalc.service

import android.content.Context
import com.skidis.rsocalc.domain.OfferRecord
import com.skidis.rsocalc.domain.CostSettings
import com.skidis.rsocalc.domain.NetOfferEstimate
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

    private val dailyCsvFile: File
        get() = csvFileFor(workingDateString)

    private fun calcsCsvFileFor(workDay: String): File =
        File(logsDir, "lyft_offer_calcs_$workDay.csv")

    private val dailyCalcsCsvFile: File
        get() = calcsCsvFileFor(workingDateString)

    private val rawDumpFile: File
        get() = rawDumpFileFor(workingDateString)

    private fun rawDumpFileFor(workDay: String): File =
        File(logsDir, "lyft_raw_nodes_$workDay.jsonl")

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
                    appendLine(toCsvRow(offer, workDay))
                }
            )
        }
    }

    fun appendOfferCalc(
        offerId: String,
        settings: CostSettings,
        estimate: NetOfferEstimate
    ) {
        synchronized(lock) {
            val workDay = workingDateString
            val calcAtLocal = currentLocalTimestamp()
            val file = calcsCsvFileFor(workDay)
            val writeHeader = !file.exists() || file.length() == 0L
            file.appendText(
                buildString {
                    if (writeHeader) {
                        appendLine(CALC_CSV_HEADER)
                    }
                    appendLine(toCalcCsvRow(offerId, calcAtLocal, workDay, settings, estimate))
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

    fun getTodayCalcsCsvFile(): File? =
        dailyCalcsCsvFile.takeIf { it.exists() && it.length() > 0L }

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
            if (dailyCalcsCsvFile.exists()) dailyCalcsCsvFile.delete()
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

    private fun escapeJson(value: String): String {
        return value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
    }

    companion object {
        internal const val WORK_DAY_CUTOFF_HOUR = 5L

        internal const val CSV_HEADER =
            "id,captured_at_local,work_day,service_tier,upfront_fare,bonus_amount,bonus_type," +
                "pickup_min,pickup_mi,pickup_address,trip_min,trip_mi,dropoff_address," +
                "total_min,total_mi,eff_hourly_rate,dollars_per_total_mi," +
                "passenger_rating,stop_count,is_scheduled,dropoff_area_status," +
                "rider_status,is_rider_verified"
        internal const val CALC_CSV_HEADER =
            "offer_id,calc_at_local,work_day," +
                "net_take_home,net_hourly_rate,effective_total_min," +
                "operating_cost,taxable_profit,estimated_tax," +
                "fuel_per_mi,other_per_mi,tax_rate_pct,deduction_per_mi," +
                "time_per_ride_min,time_per_stop_min,time_per_scheduled_min"

        internal fun toCsvRow(offer: OfferRecord, workDay: String): String {
            return listOf(
                offer.id,
                offer.capturedAt,
                workDay,
                offer.serviceTier,
                "%.2f".format(offer.upfrontFare),
                "%.2f".format(offer.bonusAmount),
                offer.bonusType.orEmpty(),
                offer.pickupMinutes.toString(),
                "%.2f".format(offer.pickupMiles),
                offer.pickupAddress,
                offer.tripMinutes.toString(),
                "%.2f".format(offer.tripMiles),
                offer.dropoffAddress,
                offer.totalMinutes.toString(),
                "%.2f".format(offer.totalMiles),
                "%.2f".format(offer.effectiveHourlyRate),
                "%.2f".format(offer.dollarsPerTotalMile),
                offer.passengerRating.displayValue,
                offer.stopCount.toString(),
                offer.isScheduled.toString(),
                offer.dropoffAreaStatus,
                offer.riderStatus,
                offer.isRiderVerified.toString()
            ).joinToString(",") { escapeCsv(it) }
        }

        internal fun toCalcCsvRow(
            offerId: String,
            calcAtLocal: String,
            workDay: String,
            settings: CostSettings,
            estimate: NetOfferEstimate
        ): String {
            return listOf(
                offerId,
                calcAtLocal,
                workDay,
                "%.2f".format(estimate.netTakeHome),
                "%.2f".format(estimate.netHourlyRate),
                "%.2f".format(estimate.effectiveTotalMinutes),
                "%.2f".format(estimate.operatingCost),
                "%.2f".format(estimate.taxableProfit),
                "%.2f".format(estimate.estimatedTax),
                "%.4f".format(settings.fuelPerMile),
                "%.4f".format(settings.otherPerMile),
                "%.2f".format(settings.marginalTaxRatePercent),
                "%.4f".format(settings.mileageDeductionPerMile),
                "%.2f".format(settings.addedTimePerRideMinutes),
                "%.2f".format(settings.addedTimePerStopMinutes),
                "%.2f".format(settings.addedTimePerScheduledMinutes),
            ).joinToString(",") { escapeCsv(it) }
        }

        internal fun parseCsvLine(line: String): List<String> {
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

        internal fun escapeCsv(value: String): String {
            val needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")
            return if (needsQuotes) {
                "\"${value.replace("\"", "\"\"")}\""
            } else {
                value
            }
        }
    }
}