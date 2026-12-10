package com.skidis.rsocalc.parser

import com.skidis.rsocalc.domain.OfferRecord
import com.skidis.rsocalc.domain.ParseResult
import com.skidis.rsocalc.domain.PassengerRating
import java.util.UUID

object LyftOfferParser {

    private val FARE_REGEX = Regex("""^\$(\d+(?:\.\d{1,2})?)$""")
    private val INLINE_FARE_REGEX = Regex("""\$(\d+(?:\.\d{1,2})?)""")
    private val BONUS_REGEX = Regex("""^\+\$(\d+(?:\.\d{1,2})?)(?:\s+(.*))?$""", RegexOption.IGNORE_CASE)
    private val LEG_REGEX = Regex("""(\d+)\s*min\s*\((\d+(?:\.\d+)?)\s*mi\)""", RegexOption.IGNORE_CASE)
    private val RATING_REGEX = Regex("""^([1-5]\.\d{1,2})$""")
    private val STOP_COUNT_REGEX = Regex("""\b(\d+)\s+stops?\b""", RegexOption.IGNORE_CASE)
    private val STREET_HINT_REGEX = Regex(
        """(\b\d{1,5}\s+[A-Za-z0-9.\s]+|\b(?:St|Ave|Rd|Blvd|Dr|Ln|Way|Pkwy|Hwy|Ct|Cir|Pl|Ter|Airport|Terminal|Station)\b|&)""",
        RegexOption.IGNORE_CASE
    )

    private val NEW_PASSENGER_BADGES = setOf(
        "new",
        "new rider",
        "new passenger"
    )

    private val KNOWN_TIERS = listOf(
        "Lyft XL",
        "Extra Comfort",
        "Lyft Black SUV",
        "Lyft Black",
        "Priority Pickup",
        "Wait & Save",
        "Shared",
        "Lyft"
    )

    fun parse(rawNodes: List<String>): ParseResult {
        val nodes = rawNodes.map { it.trim() }.filter { it.isNotEmpty() }
        if (nodes.isEmpty()) return ParseResult.NotAnOffer

        val hasAcceptCue = nodes.any {
            it.equals("Accept", ignoreCase = true) ||
                it.contains("Tap to accept", ignoreCase = true) ||
                it.contains("Slide to accept", ignoreCase = true)
        }
        val legMatches = nodes.mapNotNull { node ->
            LEG_REGEX.find(node)?.let { match ->
                val mins = match.groupValues[1].toIntOrNull()
                val miles = match.groupValues[2].toDoubleOrNull()
                if (mins != null && miles != null) Triple(node, mins, miles) else null
            }
        }

        if (!hasAcceptCue && legMatches.size < 2) {
            return ParseResult.NotAnOffer
        }

        val fare = extractFare(nodes)
            ?: return ParseResult.Incomplete("Missing upfront fare", nodes)

        if (legMatches.size < 2) {
            return ParseResult.Incomplete("Expected at least 2 time/distance legs, found ${legMatches.size}", nodes)
        }

        val pickupLeg = legMatches[0]
        val tripLegs = legMatches.drop(1)
        val tripMinutes = tripLegs.sumOf { it.second }
        val tripMiles = tripLegs.sumOf { it.third }
        val finalDropoffLeg = tripLegs.last()

        val serviceTier = extractServiceTier(nodes)
        val (bonusAmount, bonusType) = extractBonus(nodes)
        val rating = extractRating(nodes)
        val stopCount = extractStopCount(nodes, legMatches.size)
        val isScheduled = nodes.any { it.contains("Scheduled", ignoreCase = true) }
        val isRideSwitch = nodes.any {
            it.contains("Ride switch", ignoreCase = true) ||
                it.contains("Switched ride", ignoreCase = true)
        }

        val (pickupAddr, dropoffAddr) = extractAddresses(nodes, pickupLeg.first, finalDropoffLeg.first)

        val record = OfferRecord(
            id = UUID.randomUUID().toString(),
            serviceTier = serviceTier,
            upfrontFare = fare,
            bonusAmount = bonusAmount,
            bonusType = bonusType,
            pickupMinutes = pickupLeg.second,
            pickupMiles = pickupLeg.third,
            pickupAddress = pickupAddr,
            tripMinutes = tripMinutes,
            tripMiles = tripMiles,
            dropoffAddress = dropoffAddr,
            passengerRating = rating,
            stopCount = stopCount,
            isScheduled = isScheduled,
            isRideSwitch = isRideSwitch,
            rawNodes = nodes
        )

        return ParseResult.Success(record)
    }

    private fun extractFare(nodes: List<String>): Double? {
        for (node in nodes) {
            if (node.startsWith("+")) continue
            FARE_REGEX.matchEntire(node)?.let { match ->
                return match.groupValues[1].toDoubleOrNull()
            }
        }
        for (node in nodes) {
            if (node.startsWith("+") || node.contains("bonus", ignoreCase = true) || node.contains("surge", ignoreCase = true)) {
                continue
            }
            INLINE_FARE_REGEX.find(node)?.let { match ->
                return match.groupValues[1].toDoubleOrNull()
            }
        }
        return null
    }

    private fun extractServiceTier(nodes: List<String>): String {
        for (tier in KNOWN_TIERS) {
            if (nodes.any { it.equals(tier, ignoreCase = true) }) {
                return tier
            }
        }
        for (tier in KNOWN_TIERS) {
            if (nodes.any { it.contains(tier, ignoreCase = true) && !it.contains("Lyft Driver", ignoreCase = true) }) {
                return tier
            }
        }
        return "Lyft"
    }

    private fun extractBonus(nodes: List<String>): Pair<Double, String?> {
        for (node in nodes) {
            BONUS_REGEX.matchEntire(node)?.let { match ->
                val amount = match.groupValues[1].toDoubleOrNull() ?: 0.0
                val label = match.groupValues[2].trim().ifEmpty { "Bonus" }
                return amount to label
            }
        }
        return 0.0 to null
    }

    private fun extractRating(nodes: List<String>): PassengerRating {
        for (node in nodes) {
            RATING_REGEX.matchEntire(node)?.let { match ->
                val value = match.groupValues[1].toDoubleOrNull()
                if (value != null && value in 1.0..5.0) {
                    return PassengerRating.Rated(value)
                }
            }
        }
        if (nodes.any { it.lowercase() in NEW_PASSENGER_BADGES }) {
            return PassengerRating.New
        }
        return PassengerRating.Unknown
    }

    private fun extractStopCount(nodes: List<String>, totalLegCount: Int): Int {
        var explicitCount = 0
        for (node in nodes) {
            if (isStopBadge(node)) {
                val count = STOP_COUNT_REGEX.find(node)?.groupValues?.get(1)?.toIntOrNull() ?: 1
                if (count > explicitCount) {
                    explicitCount = count
                }
            }
        }
        val impliedFromLegs = (totalLegCount - 2).coerceAtLeast(0)
        return maxOf(explicitCount, impliedFromLegs)
    }

    private fun isStopBadge(text: String): Boolean {
        if (text.length > 32) return false
        return STOP_COUNT_REGEX.containsMatchIn(text) ||
            text.contains("includes stop", ignoreCase = true) ||
            text.contains("multiple stops", ignoreCase = true)
    }

    private fun extractAddresses(
        nodes: List<String>,
        pickupLegText: String,
        dropoffLegText: String
    ): Pair<String, String> {
        val pickupIdx = nodes.indexOf(pickupLegText)
        val dropoffIdx = nodes.lastIndexOf(dropoffLegText)

        val pickupCandidates = if (pickupIdx >= 0) {
            val secondLegIdx = nodes.indexOfFirst { it != pickupLegText && LEG_REGEX.containsMatchIn(it) }
            val end = if (secondLegIdx > pickupIdx) secondLegIdx else minOf(nodes.size, pickupIdx + 4)
            nodes.subList(pickupIdx + 1, end).filter { isAddressCandidate(it) }
        } else {
            emptyList()
        }

        val dropoffCandidates = if (dropoffIdx >= 0) {
            val end = minOf(nodes.size, dropoffIdx + 4)
            nodes.subList(dropoffIdx + 1, end).filter { isAddressCandidate(it) }
        } else {
            emptyList()
        }

        val pickup = pickupCandidates.firstOrNull() ?: "Unknown Pickup"
        val dropoff = dropoffCandidates.firstOrNull() ?: "Unknown Dropoff"
        return pickup to dropoff
    }

    private fun isAddressCandidate(text: String): Boolean {
        if (text.length < 4) return false
        if (text.equals("Accept", ignoreCase = true) || text.equals("Decline", ignoreCase = true)) return false
        if (text.lowercase() in NEW_PASSENGER_BADGES) return false
        if (isStopBadge(text)) return false
        if (FARE_REGEX.matches(text) || BONUS_REGEX.matches(text) || LEG_REGEX.containsMatchIn(text)) return false
        if (RATING_REGEX.matches(text)) return false
        if (KNOWN_TIERS.any { it.equals(text, ignoreCase = true) }) return false
        return STREET_HINT_REGEX.containsMatchIn(text) || text.contains(",")
    }
}
