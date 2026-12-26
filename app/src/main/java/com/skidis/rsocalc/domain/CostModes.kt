package com.skidis.rsocalc.domain

data class CostSettings(
    val fuelPerMile: Double = 0.08,
    val otherPerMile: Double = 0.22,
    val addedTimePerRideMinutes: Double = 3.0,
    val addedTimePerStopMinutes: Double = 4.0,
    val addedTimePerScheduledMinutes: Double = 10.0,
    val marginalTaxRatePercent: Double = 22.0,
    val mileageDeductionPerMile: Double = 0.70
) {
    val totalOperatingCostPerMile: Double
        get() = fuelPerMile + otherPerMile

    val marginalTaxRateFraction: Double
        get() = marginalTaxRatePercent / 100.0
}

data class NetOfferEstimate(
    val effectiveTotalMinutes: Double,
    val operatingCost: Double,
    val taxableProfit: Double,
    val estimatedTax: Double,
    val netTakeHome: Double,
    val netHourlyRate: Double
)

object CostCalculator {
    fun estimate(offer: OfferRecord, settings: CostSettings): NetOfferEstimate {
        val scheduledPenalty = if (offer.isScheduled) settings.addedTimePerScheduledMinutes else 0.0
        val effectiveTotalMinutes = offer.pickupMinutes +
            offer.tripMinutes +
            settings.addedTimePerRideMinutes +
            (offer.stopCount * settings.addedTimePerStopMinutes) +
            scheduledPenalty

        val operatingCost = offer.totalMiles * settings.totalOperatingCostPerMile
        val taxableProfit = offer.upfrontFare - (offer.totalMiles * settings.mileageDeductionPerMile)
        // Intentionally unclamped: negative taxable profit reflects a marginal tax shield on high-deadhead rides.
        val estimatedTax = taxableProfit * settings.marginalTaxRateFraction
        val netTakeHome = offer.upfrontFare - operatingCost - estimatedTax
        val netHourlyRate = if (effectiveTotalMinutes > 0.0) {
            (netTakeHome / effectiveTotalMinutes) * 60.0
        } else {
            0.0
        }

        return NetOfferEstimate(
            effectiveTotalMinutes = effectiveTotalMinutes,
            operatingCost = operatingCost,
            taxableProfit = taxableProfit,
            estimatedTax = estimatedTax,
            netTakeHome = netTakeHome,
            netHourlyRate = netHourlyRate
        )
    }
}