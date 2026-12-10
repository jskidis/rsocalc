package com.skidis.rsocalc.parser

import com.skidis.rsocalc.domain.ParseResult
import com.skidis.rsocalc.domain.PassengerRating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyftOfferParserTest {

    @Test
    fun parsesStandardLyftOfferWithBonusAndRating() {
        val nodes = listOf(
            "Lyft",
            "$14.85",
            "+$3.00 Bonus",
            "4.95",
            "5 min (1.8 mi)",
            "1234 Manchester Rd, Ballwin, MO",
            "18 min (11.2 mi)",
            "Lambert Airport Terminal 1",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue("Expected Success, got $result", result is ParseResult.Success)

        val offer = (result as ParseResult.Success).offer
        assertEquals("Lyft", offer.serviceTier)
        assertEquals(14.85, offer.upfrontFare, 0.001)
        assertEquals(3.00, offer.bonusAmount, 0.001)
        assertEquals("Bonus", offer.bonusType)
        assertEquals(PassengerRating.Rated(4.95), offer.passengerRating)
        assertEquals("4.95", offer.passengerRating.displayValue)
        assertEquals(5, offer.pickupMinutes)
        assertEquals(1.8, offer.pickupMiles, 0.001)
        assertEquals("1234 Manchester Rd, Ballwin, MO", offer.pickupAddress)
        assertEquals(18, offer.tripMinutes)
        assertEquals(11.2, offer.tripMiles, 0.001)
        assertEquals("Lambert Airport Terminal 1", offer.dropoffAddress)
        assertEquals(23, offer.totalMinutes)
        assertEquals(13.0, offer.totalMiles, 0.001)
    }

    @Test
    fun parsesExtraComfortScheduledRideWithoutBonus() {
        val nodes = listOf(
            "Extra Comfort",
            "Scheduled",
            "$26.40",
            "4.88",
            "9 min (3.4 mi)",
            "4500 Lindell Blvd, St. Louis, MO",
            "24 min (15.6 mi)",
            "Clayton Rd & Hanley Rd",
            "Tap to accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue("Expected Success, got $result", result is ParseResult.Success)

        val offer = (result as ParseResult.Success).offer
        assertEquals("Extra Comfort", offer.serviceTier)
        assertEquals(26.40, offer.upfrontFare, 0.001)
        assertEquals(0.0, offer.bonusAmount, 0.001)
        assertEquals(PassengerRating.Rated(4.88), offer.passengerRating)
        assertTrue(offer.isScheduled)
        assertEquals(9, offer.pickupMinutes)
        assertEquals(24, offer.tripMinutes)
        assertNotNull(offer.id)
    }

    @Test
    fun parsesNewPassengerBadgeWithoutFalsePositiveOnNewStreetNames() {
        val nodes = listOf(
            "Lyft",
            "$11.20",
            "New",
            "4 min (1.2 mi)",
            "450 N New Ballas Rd, Creve Coeur, MO",
            "12 min (6.4 mi)",
            "789 New Florissant Rd, Florissant, MO",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue("Expected Success, got $result", result is ParseResult.Success)

        val offer = (result as ParseResult.Success).offer
        assertEquals(PassengerRating.New, offer.passengerRating)
        assertEquals("NEW", offer.passengerRating.displayValue)
        assertEquals("450 N New Ballas Rd, Creve Coeur, MO", offer.pickupAddress)
        assertEquals("789 New Florissant Rd, Florissant, MO", offer.dropoffAddress)
    }

    @Test
    fun distinguishesUnknownRatingFromNewPassengerEvenWhenStreetStartsWithNew() {
        val nodes = listOf(
            "Lyft",
            "$9.75",
            "6 min (2.1 mi)",
            "100 New Ballas Rd, St. Louis, MO",
            "14 min (7.0 mi)",
            "300 S Grand Blvd, St. Louis, MO",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue("Expected Success, got $result", result is ParseResult.Success)

        val offer = (result as ParseResult.Success).offer
        assertEquals(PassengerRating.Unknown, offer.passengerRating)
        assertEquals("", offer.passengerRating.displayValue)
    }

    @Test
    fun ignoresNonOfferOnlineIdleScreen() {
        val nodes = listOf(
            "You're online",
            "Finding rides near West County",
            "$42.50 earned today",
            "Go offline"
        )

        val result = LyftOfferParser.parse(nodes)
        assertEquals(ParseResult.NotAnOffer, result)
    }
}
