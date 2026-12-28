package com.skidis.rsocalc.service

import com.skidis.rsocalc.domain.CostCalculator
import com.skidis.rsocalc.domain.CostSettings
import com.skidis.rsocalc.domain.OfferRecord
import com.skidis.rsocalc.domain.PassengerRating
import org.junit.Assert
import org.junit.Test
import kotlin.collections.get

class OfferLogRepositoryTest {

    @Test
    fun `offer csv header has 21 columns ending in dropoff_area_status without is_ride_switch`() {
        val headers = OfferLogRepository.CSV_HEADER.split(",")

        Assert.assertEquals(21, headers.size)
        Assert.assertEquals("id", headers[0])
        Assert.assertEquals("captured_at_local", headers[1])
        Assert.assertEquals("upfront_fare", headers[4])
        Assert.assertEquals("dropoff_area_status", headers.last())
        Assert.assertFalse(headers.contains("is_ride_switch"))
    }

    @Test
    fun `toCsvRow matches header count and escapes commas and quotes`() {
        val offer = OfferRecord(
            id = "offer-uuid-123",
            capturedAt = "2026-12-26T18:30:00-06:00",
            serviceTier = "Lyft",
            upfrontFare = 18.50,
            bonusAmount = 2.00,
            bonusType = "Bonus, \"Peak\"",
            pickupMinutes = 4,
            pickupMiles = 1.2,
            pickupAddress = "100 Main St, St Louis",
            tripMinutes = 14,
            tripMiles = 6.8,
            dropoffAddress = "200 \"Grand\" Ave, St Louis",
            dropoffAreaStatus = "10%",
            passengerRating = PassengerRating.Rated(4.95),
            stopCount = 1,
            isScheduled = true
        )

        val row = OfferLogRepository.toCsvRow(offer, workDay = "2026-12-26")
        val cols = OfferLogRepository.parseCsvLine(row)
        val headers = OfferLogRepository.CSV_HEADER.split(",")

        Assert.assertEquals(headers.size, cols.size)
        Assert.assertEquals("offer-uuid-123", cols[0])
        // Indices relied on by getLastOfferSummary()
        Assert.assertEquals("2026-12-26T18:30:00-06:00", cols[1])
        Assert.assertEquals("18.50", cols[4])
        Assert.assertEquals("Bonus, \"Peak\"", cols[6])
        Assert.assertEquals("100 Main St, St Louis", cols[9])
        Assert.assertEquals("200 \"Grand\" Ave, St Louis", cols[12])
        Assert.assertEquals("4.95", cols[17])
        Assert.assertEquals("1", cols[18])
        Assert.assertEquals("true", cols[19])
        Assert.assertEquals("10%", cols[20])
    }

    @Test
    fun `calc csv row preserves 4-decimal per-mile precision and joins on offer_id`() {
        val offer = OfferRecord(
            id = "offer-uuid-123",
            capturedAt = "2026-12-26T18:30:00-06:00",
            serviceTier = "Lyft",
            upfrontFare = 15.00,
            pickupMinutes = 5,
            pickupMiles = 2.0,
            pickupAddress = "100 Main St, St Louis",
            tripMinutes = 15,
            tripMiles = 8.0,
            dropoffAddress = "200 Oak Ave, St Louis"
        )
        val settings = CostSettings(
            fuelPerMile = 0.085,
            otherPerMile = 0.20,
            addedTimePerRideMinutes = 3.0,
            addedTimePerStopMinutes = 5.0,
            addedTimePerScheduledMinutes = 7.0,
            marginalTaxRatePercent = 15.3,
            mileageDeductionPerMile = 0.76
        )
        val estimate = CostCalculator.estimate(offer, settings)

        val headers = OfferLogRepository.CALC_CSV_HEADER.split(",")
        val row = OfferLogRepository.toCalcCsvRow(
            offerId = offer.id,
            calcAtLocal = "2026-12-26T18:30:01-06:00",
            workDay = "2026-12-26",
            settings = settings,
            estimate = estimate
        )
        val cols = OfferLogRepository.parseCsvLine(row)

        Assert.assertEquals(16, headers.size)
        Assert.assertEquals(headers.size, cols.size)
        Assert.assertEquals("offer-uuid-123", cols[0])
        Assert.assertEquals("2026-12-26T18:30:01-06:00", cols[1])
        Assert.assertEquals("2026-12-26", cols[2])
        Assert.assertEquals("%.2f".format(estimate.netTakeHome), cols[3])
        Assert.assertEquals("%.2f".format(estimate.netHourlyRate), cols[4])
        Assert.assertEquals("0.0850", cols[9])
        Assert.assertEquals("0.2000", cols[10])
        Assert.assertEquals("15.30", cols[11])
        Assert.assertEquals("0.7600", cols[12])
    }
}