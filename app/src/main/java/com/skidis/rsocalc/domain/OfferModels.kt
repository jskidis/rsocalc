package com.skidis.rsocalc.domain

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

sealed interface PassengerRating {
    data class Rated(val score: Double) : PassengerRating
    data object New : PassengerRating
    data object Unknown : PassengerRating

    val displayValue: String
        get() = when (this) {
            is Rated -> "%.2f".format(score)
            New -> "NEW"
            Unknown -> ""
        }
}

data class OfferRecord(
    val id: String,
    val capturedAt: String = OffsetDateTime.now(ZoneId.systemDefault())
        .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
    val serviceTier: String,
    val upfrontFare: Double,
    val bonusAmount: Double = 0.0,
    val bonusType: String? = null,
    val pickupMinutes: Int,
    val pickupMiles: Double,
    val pickupAddress: String,
    val tripMinutes: Int,
    val tripMiles: Double,
    val dropoffAddress: String,
    val dropoffAreaStatus: String = "",
    val riderStatus: String = "",
    val isRiderVerified: Boolean = false,
    val passengerRating: PassengerRating = PassengerRating.Unknown,
    val stopCount: Int = 0,
    val isScheduled: Boolean = false,
    val rawNodes: List<String> = emptyList()
) {
    val hasStop: Boolean get() = stopCount > 0
    val totalMinutes: Int get() = pickupMinutes + tripMinutes
    val totalMiles: Double get() = pickupMiles + tripMiles
    val effectiveHourlyRate: Double
        get() = if (totalMinutes > 0) (upfrontFare / totalMinutes) * 60.0 else 0.0
    val dollarsPerTotalMile: Double
        get() = if (totalMiles > 0.0) upfrontFare / totalMiles else 0.0
}

sealed interface ParseResult {
    data class Success(val offer: OfferRecord) : ParseResult
    data class Incomplete(val reason: String, val rawNodes: List<String>) : ParseResult
    data object NotAnOffer : ParseResult
}
