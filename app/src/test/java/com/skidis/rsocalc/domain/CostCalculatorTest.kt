package com.skidis.rsocalc.domain

import org.junit.Assert
import org.junit.Test

class CostCalculatorTest {

    private val defaultSettings = CostSettings(
        fuelPerMile = 0.08,
        otherPerMile = 0.22,
        addedTimePerRideMinutes = 3.0,
        addedTimePerStopMinutes = 4.0,
        addedTimePerScheduledMinutes = 10.0,
        marginalTaxRatePercent = 22.0,
        mileageDeductionPerMile = 0.70
    )

    @Test
    fun `estimates normal ride with friction time and marginal tax`() {
        val offer = buildOffer(
            upfrontFare = 15.00,
            pickupMinutes = 5,
            pickupMiles = 2.0,
            tripMinutes = 15,
            tripMiles = 8.0
        )

        val result = CostCalculator.estimate(offer, defaultSettings)

        // 5 + 15 + 3 (per ride) = 23 min; 10 mi * $0.30 = $3.00 op cost
        // Taxable = $15.00 - (10 * $0.70) = $8.00; tax = $8.00 * 22% = $1.76
        // Net = $15.00 - $3.00 - $1.76 = $10.24; hourly = ($10.24 / 23) * 60 = $26.713...
        Assert.assertEquals(23.0, result.effectiveTotalMinutes, 0.001)
        Assert.assertEquals(3.00, result.operatingCost, 0.001)
        Assert.assertEquals(8.00, result.taxableProfit, 0.001)
        Assert.assertEquals(1.76, result.estimatedTax, 0.001)
        Assert.assertEquals(10.24, result.netTakeHome, 0.001)
        Assert.assertEquals(26.713, result.netHourlyRate, 0.001)
    }

    @Test
    fun `adds per-stop friction time without changing net take-home`() {
        val offer = buildOffer(
            upfrontFare = 15.00,
            pickupMinutes = 5,
            pickupMiles = 2.0,
            tripMinutes = 15,
            tripMiles = 8.0,
            stopCount = 2
        )

        val result = CostCalculator.estimate(offer, defaultSettings)

        // 5 + 15 + 3 (per ride) + (2 * 4 per stop) = 31 min
        Assert.assertEquals(31.0, result.effectiveTotalMinutes, 0.001)
        Assert.assertEquals(10.24, result.netTakeHome, 0.001)
        Assert.assertEquals(19.819, result.netHourlyRate, 0.001)
    }

    @Test
    fun `adds scheduled ride friction time when isScheduled is true`() {
        val offer = buildOffer(
            upfrontFare = 15.00,
            pickupMinutes = 5,
            pickupMiles = 2.0,
            tripMinutes = 15,
            tripMiles = 8.0,
            isScheduled = true
        )

        val result = CostCalculator.estimate(offer, defaultSettings)

        // 5 + 15 + 3 (per ride) + 10 (scheduled) = 33 min
        Assert.assertEquals(33.0, result.effectiveTotalMinutes, 0.001)
        Assert.assertEquals(10.24, result.netTakeHome, 0.001)
        Assert.assertEquals(18.618, result.netHourlyRate, 0.001)
    }

    @Test
    fun `allows negative taxable profit to act as a marginal tax shield`() {
        val offer = buildOffer(
            upfrontFare = 8.00,
            pickupMinutes = 10,
            pickupMiles = 8.0,
            tripMinutes = 10,
            tripMiles = 7.0
        )

        val result = CostCalculator.estimate(offer, defaultSettings)

        // 15 total mi * $0.70 = $10.50 deduction -> -$2.50 taxable profit
        // Tax = -$2.50 * 22% = -$0.55; Net = $8.00 - $4.50 - (-$0.55) = $4.05
        Assert.assertEquals(23.0, result.effectiveTotalMinutes, 0.001)
        Assert.assertEquals(4.50, result.operatingCost, 0.001)
        Assert.assertEquals(-2.50, result.taxableProfit, 0.001)
        Assert.assertEquals(-0.55, result.estimatedTax, 0.001)
        Assert.assertEquals(4.05, result.netTakeHome, 0.001)
        Assert.assertEquals(10.565, result.netHourlyRate, 0.001)
    }

    @Test
    fun `returns zero hourly rate when effective total minutes is zero`() {
        val zeroFrictionSettings = defaultSettings.copy(
            addedTimePerRideMinutes = 0.0,
            addedTimePerStopMinutes = 0.0,
            addedTimePerScheduledMinutes = 0.0
        )
        val offer = buildOffer(
            upfrontFare = 10.00,
            pickupMinutes = 0,
            pickupMiles = 2.0,
            tripMinutes = 0,
            tripMiles = 3.0
        )

        val result = CostCalculator.estimate(offer, zeroFrictionSettings)

        Assert.assertEquals(0.0, result.effectiveTotalMinutes, 0.001)
        Assert.assertEquals(7.07, result.netTakeHome, 0.001)
        Assert.assertEquals(0.0, result.netHourlyRate, 0.001)
    }

    private fun buildOffer(
        upfrontFare: Double,
        pickupMinutes: Int,
        pickupMiles: Double,
        tripMinutes: Int,
        tripMiles: Double,
        stopCount: Int = 0,
        isScheduled: Boolean = false
    ): OfferRecord {
        return OfferRecord(
            id = "test-offer",
            serviceTier = "Lyft",
            upfrontFare = upfrontFare,
            pickupMinutes = pickupMinutes,
            pickupMiles = pickupMiles,
            pickupAddress = "100 Main St, St Louis",
            tripMinutes = tripMinutes,
            tripMiles = tripMiles,
            dropoffAddress = "200 Oak Ave, St Louis",
            stopCount = stopCount,
            isScheduled = isScheduled
        )
    }
}