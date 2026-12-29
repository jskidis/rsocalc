package com.skidis.rsocalc.parser

import com.skidis.rsocalc.domain.ParseResult
import com.skidis.rsocalc.domain.PassengerRating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertEquals(0, offer.stopCount)
        assertFalse(offer.hasStop)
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
    fun parsesOfferWithExplicitStopBadgeAndCombinedTripLeg() {
        val nodes = listOf(
            "Lyft",
            "$13.50",
            "1 stop",
            "4.91",
            "4 min (1.5 mi)",
            "14000 Manchester Rd, Manchester, MO",
            "19 min (9.8 mi)",
            "200 S Brentwood Blvd, Clayton, MO",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue("Expected Success, got $result", result is ParseResult.Success)

        val offer = (result as ParseResult.Success).offer
        assertEquals(1, offer.stopCount)
        assertTrue(offer.hasStop)
        assertEquals(4, offer.pickupMinutes)
        assertEquals(1.5, offer.pickupMiles, 0.001)
        assertEquals(19, offer.tripMinutes)
        assertEquals(9.8, offer.tripMiles, 0.001)
        assertEquals("14000 Manchester Rd, Manchester, MO", offer.pickupAddress)
        assertEquals("200 S Brentwood Blvd, Clayton, MO", offer.dropoffAddress)
    }

    @Test
    fun parsesMultiStopOfferWithThreeSeparateTimeDistanceLegs() {
        val nodes = listOf(
            "Lyft",
            "$16.25",
            "1 stop",
            "4.85",
            "5 min (2.0 mi)",
            "1000 Olive Blvd, Creve Coeur, MO",
            "8 min (3.5 mi)",
            "500 N Lindbergh Blvd, Creve Coeur, MO",
            "11 min (6.2 mi)",
            "8000 Forsyth Blvd, Clayton, MO",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue("Expected Success, got $result", result is ParseResult.Success)

        val offer = (result as ParseResult.Success).offer
        assertEquals(1, offer.stopCount)
        assertTrue(offer.hasStop)
        assertEquals(5, offer.pickupMinutes)
        assertEquals(2.0, offer.pickupMiles, 0.001)
        assertEquals("1000 Olive Blvd, Creve Coeur, MO", offer.pickupAddress)
        assertEquals(19, offer.tripMinutes)
        assertEquals(9.7, offer.tripMiles, 0.001)
        assertEquals("8000 Forsyth Blvd, Clayton, MO", offer.dropoffAddress)
        assertEquals(24, offer.totalMinutes)
        assertEquals(11.7, offer.totalMiles, 0.001)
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

    @Test
    fun `parses live Lyft Comfort offer with integer miles and decimal bonus`() {
        val nodes = listOf(
            "Reject ride", "$8.00", "Incl. $1.33 bonus", "$40.00/hr est. rate for this ride",
            "5 min • 1 mi", "Chouteau & S 21st St, St Louis",
            "7 min • 2.3 mi", "Manchester & Talmage, St Louis",
            "Drop-off in 20% Turbo Zone", "Profile image of the rider", "Jacob", "Verified", "5.0",
            "Comfort", "Accept"
        )

        val result = LyftOfferParser.parse(nodes) as ParseResult.Success
        val offer = result.offer
        assertEquals("Comfort", offer.serviceTier)
        assertEquals(8.00, offer.upfrontFare, 0.001)
        assertEquals(1.33, offer.bonusAmount, 0.001)
        assertEquals("Bonus", offer.bonusType)
        assertEquals(5, offer.pickupMinutes)
        assertEquals(1.0, offer.pickupMiles, 0.001)
        assertEquals("Chouteau & S 21st St, St Louis", offer.pickupAddress)
        assertEquals(7, offer.tripMinutes)
        assertEquals(2.3, offer.tripMiles, 0.001)
        assertEquals("Manchester & Talmage, St Louis", offer.dropoffAddress)
        assertEquals(PassengerRating.Rated(5.0), offer.passengerRating)
    }

    @Test
    fun `parses live Lyft offer with New rider badge and whole-dollar bonus`() {
        val nodes = listOf(
            "Reject ride", "$10.05", "Incl. $1 bonus", "$35.47/hr est. rate for this ride",
            "3 min • 0.5 mi", "Bellevue & Oakland, St Louis",
            "14 min • 5.4 mi", "Buchanan & North and South, St Louis",
            "MONETTA", "New", "Lyft", "Accept"
        )

        val result = LyftOfferParser.parse(nodes) as ParseResult.Success
        val offer = result.offer
        assertEquals("Lyft", offer.serviceTier)
        assertEquals(10.05, offer.upfrontFare, 0.001)
        assertEquals(1.00, offer.bonusAmount, 0.001)
        assertEquals(PassengerRating.New, offer.passengerRating)
    }

    @Test
    fun `parses live Lyft offer without bonus`() {
        val nodes = listOf(
            "Reject ride", "$10.15", "$38.06/hr est. rate for this ride",
            "3 min • 0.8 mi", "Music Center Loop & Washington, St Louis",
            "13 min • 6.4 mi", "Arco & Manchester, St Louis",
            "Drop-off in 20% Turbo Zone", "Aigerim", "Verified", "5.0", "Lyft", "Accept"
        )

        val result = LyftOfferParser.parse(nodes) as ParseResult.Success
        val offer = result.offer
        assertEquals(10.15, offer.upfrontFare, 0.001)
        assertEquals(0.0, offer.bonusAmount, 0.001)
        assertEquals(null, offer.bonusType)
    }

    @Test
    fun `parses embedded service tier when no exact tier badge exists`() {
        val nodes = listOf(
            "Extra Comfort • Verified",
            "$18.50",
            "5 min • 1.8 mi",
            "14 min • 6.2 mi",
            "4.95",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue(result is ParseResult.Success)
        assertEquals("Extra Comfort", (result as ParseResult.Success).offer.serviceTier)
    }

    @Test
    fun `prefers exact service tier node over partial tier text in another node`() {
        val nodes = listOf(
            "Extra Comfort eligible area",
            "Comfort",
            "$14.20",
            "4 min • 1.1 mi",
            "12 min • 4.5 mi",
            "5.00",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue(result is ParseResult.Success)
        assertEquals("Comfort", (result as ParseResult.Success).offer.serviceTier)
    }

    @Test
    fun `ignores Lyft Driver window label when matching partial service tier`() {
        val nodes = listOf(
            "Lyft Driver",
            "Priority Pickup • +$2.00",
            "$12.00",
            "3 min • 0.8 mi",
            "10 min • 3.4 mi",
            "4.90",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue(result is ParseResult.Success)
        assertEquals("Priority Pickup", (result as ParseResult.Success).offer.serviceTier)
    }

    @Test
    fun `ignores stop keywords in strings longer than 32 characters`() {
        val nodes = listOf(
            "Lyft",
            "$11.00",
            "4 min • 1.2 mi",
            "123 Main St, includes stop note for gate",
            "11 min • 4.0 mi",
            "456 Oak Ave, St Louis",
            "4.95",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue(result is ParseResult.Success)
        val offer = (result as ParseResult.Success).offer
        assertEquals(0, offer.stopCount)
        assertEquals("123 Main St, includes stop note for gate", offer.pickupAddress)
    }

    @Test
    fun `ignores active navigation combined with planner challenge and scheduled ride`() {
        val nodes = listOf(
            "12 min • 4.7 mi",
            "Drop off Shalonda",
            "$26 Challenge",
            "18 / 52",
            "SUGGESTED SCHEDULED RIDE",
            "16 min • 10.3 mi",
            "5:10 PM",
            "6:00 PM"
        )

        assertEquals(ParseResult.NotAnOffer, LyftOfferParser.parse(nodes))
    }

    @Test
    fun `returns Incomplete when offer cue exists without upfront fare`() {
        val nodes = listOf(
            "Lyft",
            "4 min • 1.2 mi",
            "10 min • 3.5 mi",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue(result is ParseResult.Incomplete)
        assertEquals("Missing upfront fare", (result as ParseResult.Incomplete).reason)
    }

    @Test
    fun `returns Incomplete when fewer than two time-distance legs are present`() {
        val nodes = listOf(
            "Lyft",
            "$12.00",
            "4 min • 1.2 mi",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue(result is ParseResult.Incomplete)
    }

    @Test
    fun `filters nav step distances and Ride Finder counts from addresses`() {
        val nodes = listOf(
            "Lyft",
            "$14.00",
            "3 min • 0.8 mi",
            "0.2 mi",
            "400 ft",
            "1000 Market St, St Louis",
            "15 min • 6.5 mi",
            "3 available rides",
            "4500 Lindell Blvd, St Louis",
            "Accept"
        )

        val offer = (LyftOfferParser.parse(nodes) as ParseResult.Success).offer
        assertEquals("1000 Market St, St Louis", offer.pickupAddress)
        assertEquals("4500 Lindell Blvd, St Louis", offer.dropoffAddress)
    }

    @Test
    fun `prefers plus bonus over incl bonus and preserves custom label`() {
        val plusAndIncl = listOf(
            "Lyft",
            "$15.00",
            "Incl. $1.00 bonus",
            "+$3.00 Turbo",
            "4 min • 1.0 mi",
            "12 min • 5.0 mi",
            "Accept"
        )

        val offer = (LyftOfferParser.parse(plusAndIncl) as ParseResult.Success).offer
        assertEquals(3.00, offer.bonusAmount, 0.001)
        assertEquals("Turbo", offer.bonusType)
    }

    @Test
    fun `extracts inline fare while ignoring hourly rate and challenge amounts`() {
        val nodes = listOf(
            "Lyft",
            "$26 Challenge",
            "$42.00/hr est. rate",
            "Upfront pay: $13.75",
            "4 min • 1.1 mi",
            "11 min • 4.2 mi",
            "Accept"
        )

        val offer = (LyftOfferParser.parse(nodes) as ParseResult.Success).offer
        assertEquals(13.75, offer.upfrontFare, 0.001)
    }

    @Test
    fun `ignores Ride Finder Request match cards`() {
        val nodes = listOf(
            "Aldine & Bishop Pl Scott, St Louis",
            "Drop-off in busy area",
            "Rider is usually ready at pickup",
            "Leeann",
            "4.9",
            "Lyft",
            "Request match",
            "You've viewed all new rides",
            "$22.04",
            "Incl. $5.09 in bonuses",
            "$55.10/hr est. rate for this ride",
            "Close"
        )

        assertEquals(ParseResult.NotAnOffer, LyftOfferParser.parse(nodes))
    }

    @Test
    fun `queued offer with active ride above and below parses identically`() {
        val frame1ActiveAbove = listOf(
            "1 min • 0.6 mi",
            "Drop off Michael",
            "0",
            "Navigation in Android Auto",
            "Bailout button",
            "Maneuver icon",
            "0.6 mi",
            "100 N Kingshighway Blvd",
            "Emergency map button",
            "Reject ride",
            "Add to queue",
            "$14.09",
            "Incl. $1.28 bonus",
            "$52.83/hr est. rate for this ride",
            "3 min • 0.7 mi",
            "McPherson & N Euclid, St Louis",
            "13 min • 5.3 mi",
            "S Jefferson & Shenandoah, St Louis",
            "Richard",
            "Verified",
            "5.0",
            "Lyft",
            "Add",
            "Report realtime feedback"
        )

        val frame2ActiveBelow = listOf(
            "Reject ride",
            "Add to queue",
            "$14.09",
            "Incl. $1.28 bonus",
            "$52.83/hr est. rate for this ride",
            "3 min • 0.7 mi",
            "McPherson & N Euclid, St Louis",
            "13 min • 5.3 mi",
            "S Jefferson & Shenandoah, St Louis",
            "Richard",
            "Verified",
            "5.0",
            "Lyft",
            "Add",
            "1 min • 0.6 mi",
            "Drop off Michael",
            "0",
            "Navigation in Android Auto",
            "Bailout button",
            "Maneuver icon",
            "0.6 mi",
            "100 N Kingshighway Blvd",
            "Emergency map button",
            "Report realtime feedback"
        )

        val res1 = LyftOfferParser.parse(frame1ActiveAbove)
        val res2 = LyftOfferParser.parse(frame2ActiveBelow)
        assertTrue(res1 is ParseResult.Success)
        assertTrue(res2 is ParseResult.Success)

        val offer1 = (res1 as ParseResult.Success).offer
        val offer2 = (res2 as ParseResult.Success).offer

        // Verify neither frame leaked the active ride ("100 N Kingshighway Blvd", 1 min / 0.6 mi)
        assertEquals("McPherson & N Euclid, St Louis", offer1.pickupAddress)
        assertEquals("S Jefferson & Shenandoah, St Louis", offer1.dropoffAddress)
        assertEquals(3, offer1.pickupMinutes)
        assertEquals(0.7, offer1.pickupMiles, 0.01)
        assertEquals(13, offer1.tripMinutes)
        assertEquals(5.3, offer1.tripMiles, 0.01)
        assertEquals(0, offer1.stopCount)

        // Verify both frames produce identical offer fields so deduplication collapses them
        assertEquals(offer1.upfrontFare, offer2.upfrontFare, 0.001)
        assertEquals(offer1.pickupAddress, offer2.pickupAddress)
        assertEquals(offer1.dropoffAddress, offer2.dropoffAddress)
        assertEquals(offer1.pickupMinutes, offer2.pickupMinutes)
        assertEquals(offer1.pickupMiles, offer2.pickupMiles, 0.01)
        assertEquals(offer1.tripMinutes, offer2.tripMinutes)
        assertEquals(offer1.tripMiles, offer2.tripMiles, 0.01)
        assertEquals(offer1.stopCount, offer2.stopCount)
    }

    @Test
    fun `queued offer trims head starting at Add to queue when Reject ride is absent`() {
        val nodes = listOf(
            "2 min • 1.3 mi",
            "Drop off Savion",
            "Navigation in Android Auto",
            "13818 Rider Trail N",
            "Add to queue",
            "$22.12",
            "$60.32/hr est. rate for this ride",
            "2 min • 0.2 mi",
            "Rider Trl N, Earth City",
            "20 min • 14.3 mi",
            "Maurer & Normandale, St Louis",
            "Mario",
            "5.0",
            "Lyft",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue(result is ParseResult.Success)
        val offer = (result as ParseResult.Success).offer

        assertEquals("Rider Trl N, Earth City", offer.pickupAddress)
        assertEquals("Maurer & Normandale, St Louis", offer.dropoffAddress)
        assertEquals(2, offer.pickupMinutes)
        assertEquals(0.2, offer.pickupMiles, 0.01)
        assertEquals(20, offer.tripMinutes)
        assertEquals(14.3, offer.tripMiles, 0.01)
        assertEquals(0, offer.stopCount)
    }

    @Test
    fun `extracts busy dropoffAreaStatus without affecting dropoff address`() {
        val nodes = listOf(
            "Reject ride",
            "$33.02",
            "Incl. $3 bonus",
            "$49.53/hr est. rate for this ride",
            "5 min • 1.1 mi",
            "West County Center, St Louis",
            "35 min • 23 mi",
            "Exuma & Managua, St Louis",
            "Drop-off in busy area",
            "Sherry",
            "5.0",
            "Lyft",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue(result is ParseResult.Success)
        val offer = (result as ParseResult.Success).offer

        assertEquals("Busy", offer.dropoffAreaStatus)
        assertEquals("Exuma & Managua, St Louis", offer.dropoffAddress)
    }

    @Test
    fun `extracts percentage turbo zone dropoffAreaStatus`() {
        val nodes = listOf(
            "Reject ride",
            "$12.15",
            "Incl. $1.10 bonus",
            "$36.45/hr est. rate for this ride",
            "3 min • 0.5 mi",
            "Barnes-Jewish Hospital Plz & S Kingshighway, St Louis",
            "17 min • 5.5 mi",
            "Huntsville & Rosewood, St Louis",
            "Drop-off in 10% Turbo Zone",
            "Profile image of the rider",
            "Francine",
            "Verified",
            "4.9",
            "Lyft",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue(result is ParseResult.Success)
        val offer = (result as ParseResult.Success).offer

        assertEquals("10%", offer.dropoffAreaStatus)
        assertEquals("Huntsville & Rosewood, St Louis", offer.dropoffAddress)
    }

    @Test
    fun `extracts flash turbo and bonus area wording variants for dropoffAreaStatus`() {
        val flashTurboNodes = listOf(
            "Reject ride",
            "$18.00",
            "$40.00/hr est. rate for this ride",
            "4 min • 1.0 mi",
            "100 Main St, St Louis",
            "15 min • 6.0 mi",
            "200 Oak Ave, St Louis",
            "Drop-off in a 15% Flash Turbo Zone",
            "Alex",
            "4.9",
            "Lyft",
            "Accept"
        )
        val bonusAreaNodes = listOf(
            "Reject ride",
            "$18.00",
            "$40.00/hr est. rate for this ride",
            "4 min • 1.0 mi",
            "100 Main St, St Louis",
            "15 min • 6.0 mi",
            "200 Oak Ave, St Louis",
            "Drop-off in a 20% bonus area",
            "Alex",
            "4.9",
            "Lyft",
            "Accept"
        )

        val flashOffer = (LyftOfferParser.parse(flashTurboNodes) as ParseResult.Success).offer
        val bonusOffer = (LyftOfferParser.parse(bonusAreaNodes) as ParseResult.Success).offer

        assertEquals("15%", flashOffer.dropoffAreaStatus)
        assertEquals("20%", bonusOffer.dropoffAreaStatus)
    }

    @Test
    fun `leaves dropoffAreaStatus empty when no status badge is present`() {
        val nodes = listOf(
            "Reject ride",
            "$14.09",
            "Incl. $1.28 bonus",
            "$52.83/hr est. rate for this ride",
            "3 min • 0.7 mi",
            "McPherson & N Euclid, St Louis",
            "13 min • 5.3 mi",
            "S Jefferson & Shenandoah, St Louis",
            "Richard",
            "Verified",
            "5.0",
            "Lyft",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue(result is ParseResult.Success)
        val offer = (result as ParseResult.Success).offer

        assertEquals("", offer.dropoffAreaStatus)
    }

    @Test
    fun `ignores driver location busy and turbo banners for dropoffAreaStatus`() {
        val nodes = listOf(
            "You're in a busy area",
            "You're in a Flash Turbo zone",
            "Reject ride",
            "$14.09",
            "$52.83/hr est. rate for this ride",
            "3 min • 0.7 mi",
            "McPherson & N Euclid, St Louis",
            "13 min • 5.3 mi",
            "S Jefferson & Shenandoah, St Louis",
            "Richard",
            "5.0",
            "Lyft",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue(result is ParseResult.Success)
        val offer = (result as ParseResult.Success).offer

        assertEquals("", offer.dropoffAreaStatus)
    }

    @Test
    fun `ignores unrelated airport drop-off tag for dropoffAreaStatus`() {
        val nodes = listOf(
            "Reject ride",
            "$26.50",
            "$45.00/hr est. rate for this ride",
            "6 min • 2.1 mi",
            "100 S 4th St, St Louis",
            "24 min • 15.2 mi",
            "Lambert Terminal 1, St Louis",
            "Airport drop-off",
            "Jordan",
            "5.0",
            "Lyft",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue(result is ParseResult.Success)
        val offer = (result as ParseResult.Success).offer

        assertEquals("", offer.dropoffAreaStatus)
    }

    @Test
    fun `ignores mid-ride destination change card with upfront fare and est rate`() {
        val nodes = listOf(
            "Drop-off location changed",
            "Pickup Completed",
            "$17.04",
            "$85.20/hr est. rate for this ride",
            "4 min • 0.0 mi",
            "Des Peres Rd, St Louis",
            "8 min • 3.9 mi",
            "Conway Rd & Marvilla Ln, St Louis",
            "Passenger",
            "5.0",
            "Lyft"
        )

        assertEquals(ParseResult.NotAnOffer, LyftOfferParser.parse(nodes))
    }

    @Test
    fun `ignores card containing Drop-off location changed even without Pickup Completed`() {
        val nodes = listOf(
            "Drop-off location changed",
            "$17.04",
            "$85.20/hr est. rate for this ride",
            "4 min • 0.0 mi",
            "Des Peres Rd, St Louis",
            "8 min • 3.9 mi",
            "Conway Rd & Marvilla Ln, St Louis",
            "5.0",
            "Lyft"
        )

        assertEquals(ParseResult.NotAnOffer, LyftOfferParser.parse(nodes))
    }

    @Test
    fun `ignores card containing Pickup Completed even without Drop-off location changed`() {
        val nodes = listOf(
            "Pickup Completed",
            "16 min • 9.3 mi",
            "Olive Blvd & Swingley Ridge Rd, Chesterfield",
            "$17.04",
            "$45.00/hr est. rate for this ride",
            "14 min • 9.2 mi",
            "Aneaus",
            "4.9",
            "Lyft"
        )

        assertEquals(ParseResult.NotAnOffer, LyftOfferParser.parse(nodes))
    }

    @Test
    fun `extracts previous rating into riderStatus`() {
        val nodes = listOf(
            "Reject ride",
            "$10.12",
            "Incl. $1 bonus",
            "$46.70/hr est. rate for this ride",
            "6 min • 1.8 mi",
            "Blaine & Tower Grove, St Louis",
            "7 min • 3.5 mi",
            "Fyler & Jamieson, St Louis",
            "Drop-off in busy area",
            "You gave them 5 stars on last ride",
            "Aaron",
            "5.0",
            "Lyft",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes) as ParseResult.Success
        assertEquals("5 stars last", result.offer.riderStatus)
        assertFalse(result.offer.isRiderVerified)
    }

    @Test
    fun `extracts singular 1 star rating into riderStatus`() {
        val nodes = listOf(
            "Reject ride",
            "$10.12",
            "$40.00/hr est. rate for this ride",
            "6 min • 1.8 mi",
            "Blaine & Tower Grove, St Louis",
            "7 min • 3.5 mi",
            "Fyler & Jamieson, St Louis",
            "You gave them 1 star on last ride",
            "Aaron",
            "4.2",
            "Lyft",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes) as ParseResult.Success
        assertEquals("1 star last", result.offer.riderStatus)
        assertFalse(result.offer.isRiderVerified)
    }

    @Test
    fun `extracts usually ready badge into riderStatus`() {
        val nodes = listOf(
            "Reject ride",
            "$22.04",
            "Incl. $5.09 in bonuses",
            "$55.10/hr est. rate for this ride",
            "14 min • 8.7 mi",
            "Pennell, St Louis",
            "22 min • 8.5 mi",
            "Aldine & Bishop Pl Scott, St Louis",
            "Drop-off in busy area",
            "Rider is usually ready at pickup",
            "Leeann",
            "4.9",
            "Lyft",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes) as ParseResult.Success
        assertEquals("Usually ready", result.offer.riderStatus)
        assertFalse(result.offer.isRiderVerified)
    }

    @Test
    fun `sets isRiderVerified without overriding riderStatus`() {
        val verifiedOnlyNodes = listOf(
            "Reject ride",
            "$22.12",
            "$35.87/hr est. rate for this ride",
            "11 min • 4.3 mi",
            "Clayton & Fairborn, St Louis",
            "26 min • 16.3 mi",
            "Carmelita & Gladiola, Florissant",
            "Kyra",
            "Verified",
            "5.0",
            "Lyft",
            "Accept"
        )
        val bothNodes = listOf(
            "Reject ride",
            "$10.06",
            "$54.87/hr est. rate for this ride",
            "4 min • 1.6 mi",
            "Clayton & Concordia, St Louis",
            "7 min • 2.7 mi",
            "Delmar & Limit, St Louis",
            "You gave them 5 stars on last ride",
            "pascal",
            "Verified",
            "5.0",
            "Lyft",
            "Accept"
        )

        val verifiedOnly = LyftOfferParser.parse(verifiedOnlyNodes) as ParseResult.Success
        assertEquals("", verifiedOnly.offer.riderStatus)
        assertTrue(verifiedOnly.offer.isRiderVerified)

        val both = LyftOfferParser.parse(bothNodes) as ParseResult.Success
        assertEquals("5 stars last", both.offer.riderStatus)
        assertTrue(both.offer.isRiderVerified)
    }

    @Test
    fun `leaves riderStatus empty and isRiderVerified false when no rider tags are present`() {
        val nodes = listOf(
            "Reject ride",
            "$12.00",
            "$36.00/hr est. rate for this ride",
            "5 min • 1.5 mi",
            "Clayton & Concordia, St Louis",
            "10 min • 4.0 mi",
            "Delmar & Limit, St Louis",
            "Alex",
            "4.9",
            "Lyft",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes) as ParseResult.Success
        assertEquals("", result.offer.riderStatus)
        assertFalse(result.offer.isRiderVerified)
    }
}