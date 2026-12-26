package com.skidis.rsocalc.service

import android.content.Context
import com.skidis.rsocalc.domain.CostSettings

class CostSettingsRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): CostSettings {
        val defaults = CostSettings()
        return CostSettings(
            fuelPerMile = getDouble(KEY_FUEL_PER_MILE, defaults.fuelPerMile),
            otherPerMile = getDouble(KEY_OTHER_PER_MILE, defaults.otherPerMile),
            addedTimePerRideMinutes = getDouble(KEY_TIME_PER_RIDE, defaults.addedTimePerRideMinutes),
            addedTimePerStopMinutes = getDouble(KEY_TIME_PER_STOP, defaults.addedTimePerStopMinutes),
            addedTimePerScheduledMinutes = getDouble(KEY_TIME_PER_SCHEDULED, defaults.addedTimePerScheduledMinutes),
            marginalTaxRatePercent = getDouble(KEY_MARGINAL_TAX_RATE, defaults.marginalTaxRatePercent),
            mileageDeductionPerMile = getDouble(KEY_MILEAGE_DEDUCTION, defaults.mileageDeductionPerMile)
        )
    }

    fun save(settings: CostSettings) {
        prefs.edit()
            .putString(KEY_FUEL_PER_MILE, settings.fuelPerMile.toString())
            .putString(KEY_OTHER_PER_MILE, settings.otherPerMile.toString())
            .putString(KEY_TIME_PER_RIDE, settings.addedTimePerRideMinutes.toString())
            .putString(KEY_TIME_PER_STOP, settings.addedTimePerStopMinutes.toString())
            .putString(KEY_TIME_PER_SCHEDULED, settings.addedTimePerScheduledMinutes.toString())
            .putString(KEY_MARGINAL_TAX_RATE, settings.marginalTaxRatePercent.toString())
            .putString(KEY_MILEAGE_DEDUCTION, settings.mileageDeductionPerMile.toString())
            .apply()
    }

    private fun getDouble(key: String, defaultValue: Double): Double {
        return prefs.getString(key, null)?.toDoubleOrNull() ?: defaultValue
    }

    companion object {
        private const val PREFS_NAME = "rsocalc_prefs"
        private const val KEY_FUEL_PER_MILE = "cost_fuel_per_mile"
        private const val KEY_OTHER_PER_MILE = "cost_other_per_mile"
        private const val KEY_TIME_PER_RIDE = "cost_time_per_ride_min"
        private const val KEY_TIME_PER_STOP = "cost_time_per_stop_min"
        private const val KEY_TIME_PER_SCHEDULED = "cost_time_per_scheduled_min"
        private const val KEY_MARGINAL_TAX_RATE = "cost_marginal_tax_rate_pct"
        private const val KEY_MILEAGE_DEDUCTION = "cost_mileage_deduction_per_mile"
    }
}
