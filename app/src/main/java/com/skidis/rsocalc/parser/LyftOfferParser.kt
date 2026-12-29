package com.skidis.rsocalc.parser

import com.skidis.rsocalc.domain.OfferRecord
import com.skidis.rsocalc.domain.ParseResult
import com.skidis.rsocalc.domain.PassengerRating
import java.util.UUID

object LyftOfferParser {

    private val FARE_REGEX = Regex("""^\$(\d+(?:\.\d{1,2})?)$""")
    private val INLINE_FARE_REGEX = Regex("""\$(\d+(?:\.\d{1,2})?)""")
    private val PLUS_BONUS_REGEX = Regex(
        """^\+\$(\d+(?:\.\d{1,2})?)(?:\s+(.*))?$""",
        RegexOption.IGNORE_CASE
    )
    private val INCL_BONUS_REGEX = Regex(
        """^Incl\.?\s+\$(\d+(?:\.\d{1,2})?)\s+(?:in\s+)?(.+)$""",
        RegexOption.IGNORE_CASE
    )
    private val LEG_REGEX = Regex(
        """(\d+)\s*min\s*(?:\(|[•·\-/]\s*)(\d+(?:\.\d+)?)\s*mi\)?""",
        RegexOption.IGNORE_CASE
    )
    private val NAV_STEP_DISTANCE_REGEX = Regex(
        """^\d+(?:\.\d+)?\s*(?:mi|ft)$""",
        RegexOption.IGNORE_CASE
    )
    private val AVAILABLE_RIDES_REGEX = Regex(
        """^\d+\s+available\s+rides?$""",
        RegexOption.IGNORE_CASE
    )
    private val RATING_REGEX = Regex("""^([1-5]\.\d{1,2})$""")
    private val STOP_COUNT_REGEX = Regex(
        """\b(\d+)\s+stops?\b""",
        RegexOption.IGNORE_CASE
    )
    private val STREET_HINT_REGEX = Regex(
        """(\b\d{1,5}\s+[A-Za-z0-9.\s]+|\b(?:St|Ave|Rd|Blvd|Dr|Ln|Way|Pkwy|Hwy|Ct|Cir|Pl|Ter|Airport|Terminal|Station)\b|&)""",
        RegexOption.IGNORE_CASE
    )
    private val DROPOFF_AREA_PERCENT_REGEX = Regex(
        """^drop[\s-]?off\s+in\s+(?:a\s+)?(\d+%)\s+(?:turbo|flash\s+turbo|bonus)\s+(?:zone|area)$""",
        RegexOption.IGNORE_CASE
    )
    private val DROPOFF_AREA_BUSY_REGEX = Regex(
        """^drop[\s-]?off\s+in\s+(?:a\s+)?busy\s+(?:area|zone)$""",
        RegexOption.IGNORE_CASE
    )
    private val RIDER_LAST_RATING_REGEX = Regex(
        """^you\s+gave\s+them\s+(\d+)\s+stars?\s+on\s+last\s+ride$""",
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
        "Comfort",
        "Lyft Black SUV",
        "Lyft Black",
        "Priority Pickup",
        "Wait & Save",
        "Shared",
        "Lyft"
    )

    fun parse(rawNodes: List<String>): ParseResult {
        val nodes = rawNodes.map { it.trim() }.filter { it.isNotEmpty() }
        if (nodes.isEmpty() || isRideFinderCard(nodes) || isDestinationChangeCard(nodes) || !hasOfferActionCue(nodes)) {
            return ParseResult.NotAnOffer
        }

        val offerNodes = sliceOfferCardNodes(nodes)
        val fare = extractFare(offerNodes) ?: extractFare(nodes)
        val legMatches = offerNodes.mapIndexedNotNull { idx, node ->
            LEG_REGEX.find(node)?.let { match ->
                val mins = match.groupValues[1].toIntOrNull()
                val miles = match.groupValues[2].toDoubleOrNull()
                if (mins != null && miles != null) LegMatch(idx, node, mins, miles) else null
            }
        }

        return when {
            fare == null -> ParseResult.Incomplete("Missing upfront fare", nodes)
            legMatches.size < 2 -> ParseResult.Incomplete(
                "Expected at least 2 time/distance legs, found ${legMatches.size}",
                nodes
            )
            else -> parseValid(
                fullNodes = nodes,
                offerNodes = offerNodes,
                legMatches = legMatches,
                fare = fare
            )
        }
    }

    private fun sliceOfferCardNodes(nodes: List<String>): List<String> {
        // Frame 1 on queued offers places active-ride nav nodes ABOVE "Reject ride".
        val startIdx = nodes.indexOfFirst {
            it.equals("Reject ride", ignoreCase = true) ||
                it.equals("Add to queue", ignoreCase = true)
        }.let { if (it >= 0) it else 0 }

        val fromStart = nodes.subList(startIdx, nodes.size)

        // Queued offers append active-ride telemetry right after the "Add" button.
        val addIdx = fromStart.indexOfFirst { it.equals("Add", ignoreCase = true) }
        return if (addIdx > 0) {
            fromStart.subList(0, addIdx)
        } else {
            val activeRideIdx = fromStart.indexOfFirst { node ->
                node.startsWith("Drop off ", ignoreCase = true) ||
                    node.startsWith("Pick up ", ignoreCase = true) ||
                    node.equals("Navigation in Android Auto", ignoreCase = true)
            }
            if (activeRideIdx > 0) fromStart.subList(0, activeRideIdx) else fromStart
        }
    }

    private fun parseValid(
        fullNodes: List<String>,
        offerNodes: List<String>,
        legMatches: List<LegMatch>,
        fare: Double
    ): ParseResult {
        val pickupLeg = legMatches[0]
        val tripLegs = legMatches.drop(1)
        val tripMinutes = tripLegs.sumOf { it.minutes }
        val tripMiles = tripLegs.sumOf { it.miles }
        val finalDropoffLeg = tripLegs.last()

        val serviceTier = extractServiceTier(offerNodes)
        val (bonusAmount, bonusType) = extractBonus(offerNodes)
        val rating = extractRating(offerNodes)
        val stopCount = extractStopCount(offerNodes)
        val isScheduled = offerNodes.any { it.contains("Scheduled", ignoreCase = true) }

        val (pickupAddr, dropoffAddr) = extractAddresses(
            nodes = offerNodes,
            pickupLegIdx = pickupLeg.index,
            dropoffLegIdx = finalDropoffLeg.index
        )
        val dropoffAreaStatus = extractDropoffAreaStatus(offerNodes)
        val riderStatus = extractRiderStatus(offerNodes)
        val isRiderVerified = offerNodes.any { it.equals("Verified", ignoreCase = true) }

        val record = OfferRecord(
            id = UUID.randomUUID().toString(),
            serviceTier = serviceTier,
            upfrontFare = fare,
            bonusAmount = bonusAmount,
            bonusType = bonusType,
            pickupMinutes = pickupLeg.minutes,
            pickupMiles = pickupLeg.miles,
            pickupAddress = pickupAddr,
            tripMinutes = tripMinutes,
            tripMiles = tripMiles,
            dropoffAddress = dropoffAddr,
            dropoffAreaStatus = dropoffAreaStatus,
            riderStatus = riderStatus,
            isRiderVerified = isRiderVerified,
            passengerRating = rating,
            stopCount = stopCount,
            isScheduled = isScheduled,
            rawNodes = fullNodes
        )

        return ParseResult.Success(record)
    }

    private data class LegMatch(
        val index: Int,
        val rawText: String,
        val minutes: Int,
        val miles: Double
    )

    private fun hasOfferActionCue(nodes: List<String>): Boolean = nodes.any {
        it.equals("Accept", ignoreCase = true) ||
            it.equals("Reject ride", ignoreCase = true) ||
            it.contains("Tap to accept", ignoreCase = true) ||
            it.contains("Slide to accept", ignoreCase = true) ||
            it.contains("/hr est. rate", ignoreCase = true)
    }

    private fun isRideFinderCard(nodes: List<String>): Boolean = nodes.any {
        it.equals("Request match", ignoreCase = true) ||
            it.contains("You've viewed all new rides", ignoreCase = true) ||
            it.contains("Select a ride on the map to review", ignoreCase = true)
    }

    private fun isDestinationChangeCard(nodes: List<String>): Boolean = nodes.any {
        it.contains("Drop-off location changed", ignoreCase = true) ||
            it.equals("Pickup Completed", ignoreCase = true)
    }

    private fun extractFare(nodes: List<String>): Double? {

        fun fareMatch(): Double? {
            return nodes.firstNotNullOfOrNull { node ->
                FARE_REGEX.matchEntire(node)?.groupValues?.get(1)?.toDoubleOrNull()
            }
        }

        fun inlineFareMatch(): Double? {
            return nodes.asSequence().filterNot { node ->
                node.startsWith("+") ||
                    node.startsWith("Incl", ignoreCase = true) ||
                    node.contains("bonus", ignoreCase = true) ||
                    node.contains("surge", ignoreCase = true) ||
                    node.contains("Challenge", ignoreCase = true) ||
                    node.contains("/hr", ignoreCase = true)
            }.firstNotNullOfOrNull { node ->
                INLINE_FARE_REGEX.find(node)?.groupValues?.get(1)?.toDoubleOrNull()
            }
        }

        return fareMatch() ?: inlineFareMatch()
    }

    private fun extractServiceTier(nodes: List<String>): String {
        fun findExactMatch(): String? {
            return KNOWN_TIERS.firstOrNull { tier ->
                nodes.any { it.equals(tier, ignoreCase = true) }
            }
        }

        fun findPartialMatch(): String? {
            return KNOWN_TIERS.firstOrNull { tier ->
                nodes.any {
                    it.contains(tier, ignoreCase = true) &&
                        !it.contains("Lyft Driver", ignoreCase = true)
                }
            }
        }

        return findExactMatch() ?: findPartialMatch() ?: "Lyft"
    }

    private fun extractBonus(nodes: List<String>): Pair<Double, String?> {
        fun planBonusMatch(): Pair<Double, String?>? {
            return nodes.firstNotNullOfOrNull { node ->
                PLUS_BONUS_REGEX.matchEntire(node)?.let { match ->
                    val amount = match.groupValues[1].toDoubleOrNull() ?: 0.0
                    val label = match.groupValues[2].trim().ifEmpty { "Bonus" }
                    amount to label
                }
            }
        }

        fun inclBonusMatch(): Pair<Double, String?>? {
            return nodes.firstNotNullOfOrNull { node ->
                INCL_BONUS_REGEX.matchEntire(node)?.let { match ->
                    val amount = match.groupValues[1].toDoubleOrNull() ?: 0.0
                    val rawLabel = match.groupValues[2].trim()
                    val label = if (
                        rawLabel.equals("bonus", ignoreCase = true) ||
                        rawLabel.equals("bonuses", ignoreCase = true)
                    ) {
                        "Bonus"
                    } else {
                        rawLabel.ifEmpty { "Bonus" }
                    }
                    amount to label
                }
            }
        }
        return planBonusMatch() ?: inclBonusMatch() ?: (0.0 to null)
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

        return if (nodes.any { it.lowercase() in NEW_PASSENGER_BADGES }) PassengerRating.New
        else PassengerRating.Unknown
    }

    private fun extractStopCount(offerNodes: List<String>): Int {
        var explicitCount = 0
        for (node in offerNodes) {
            if (isStopBadge(node)) {
                val parsed = STOP_COUNT_REGEX.find(node)?.groupValues?.get(1)?.toIntOrNull()
                val count = parsed ?: if (node.contains("multiple stops", ignoreCase = true)) 2 else 1
                if (count > explicitCount) {
                    explicitCount = count
                }
            }
        }
        return explicitCount
    }

    private fun isStopBadge(text: String): Boolean {
        return (text.length <= 32) && (
            STOP_COUNT_REGEX.containsMatchIn(text) ||
                text.contains("includes stop", ignoreCase = true) ||
                text.contains("multiple stops", ignoreCase = true)
            )
    }

    private fun extractAddresses(nodes: List<String>, pickupLegIdx: Int, dropoffLegIdx: Int): Pair<String, String> {
        val pickupCandidates = if (pickupLegIdx >= 0) {
            val nextLegIdx = nodes.withIndex().indexOfFirst { (idx, text) ->
                idx > pickupLegIdx && LEG_REGEX.containsMatchIn(text)
            }
            val end = if (nextLegIdx > pickupLegIdx) nextLegIdx else minOf(nodes.size, pickupLegIdx + 4)
            nodes.subList(pickupLegIdx + 1, end).filter { isAddressCandidate(it) }
        } else {
            emptyList()
        }

        val dropoffCandidates = if (dropoffLegIdx >= 0) {
            val end = minOf(nodes.size, dropoffLegIdx + 4)
            nodes.subList(dropoffLegIdx + 1, end).filter { isAddressCandidate(it) }
        } else {
            emptyList()
        }

        val pickup = pickupCandidates.firstOrNull() ?: "Unknown Pickup"
        val dropoff = dropoffCandidates.firstOrNull() ?: "Unknown Dropoff"
        return pickup to dropoff
    }

    private fun isAddressCandidate(text: String): Boolean {
        if (text.length < 4) return false
        if (NAV_STEP_DISTANCE_REGEX.matches(text) || AVAILABLE_RIDES_REGEX.matches(text)) return false
        if (
            text.equals("Accept", ignoreCase = true) ||
            text.equals("Decline", ignoreCase = true) ||
            text.equals("Reject ride", ignoreCase = true)
        ) {
            return false
        }
        if (text.lowercase() in NEW_PASSENGER_BADGES) return false
        if (isStopBadge(text)) return false
        if (
            FARE_REGEX.matches(text) ||
            PLUS_BONUS_REGEX.matches(text) ||
            INCL_BONUS_REGEX.matches(text) ||
            LEG_REGEX.containsMatchIn(text)
        ) {
            return false
        }
        if (RATING_REGEX.matches(text)) return false
        if (KNOWN_TIERS.any { it.equals(text, ignoreCase = true) }) return false
        return STREET_HINT_REGEX.containsMatchIn(text) || text.contains(",")
    }

    private fun extractDropoffAreaStatus(offerNodes: List<String>): String {
        for (node in offerNodes) {
            DROPOFF_AREA_PERCENT_REGEX.matchEntire(node)?.let { match ->
                return match.groupValues[1]
            }
            if (DROPOFF_AREA_BUSY_REGEX.matches(node)) {
                return "busy"
            }
        }
        return ""
    }

    private fun extractRiderStatus(offerNodes: List<String>): String {
        for (node in offerNodes) {
            RIDER_LAST_RATING_REGEX.matchEntire(node)?.let { match ->
                val stars = match.groupValues[1]
                return if (stars == "1") "1 star last" else "$stars stars last"
            }
            if (node.equals("Rider is usually ready at pickup", ignoreCase = true)) {
                return "Usually ready"
            }
        }
        return ""
    }
}