package com.skidis.rsocalc.service

import com.skidis.rsocalc.domain.OfferRecord
import com.skidis.rsocalc.domain.PassengerRating

object SimulatedOffers {

    data class Fixture(
        val label: String,
        val offer: OfferRecord
    )

    val all: List<Fixture> = listOf(
        Fixture(
            label = "Dark Green • 1 Stop • 5.0",
            offer = OfferRecord(
                id = "sim-dark-green-stop",
                serviceTier = "Lyft",
                upfrontFare = 30.00,
                pickupMinutes = 6,
                pickupMiles = 2.3,
                pickupAddress = "East & South, St Louis",
                tripMinutes = 20,
                tripMiles = 13.7,
                dropoffAddress = "N Leonard & Washington, St Louis",
                passengerRating = PassengerRating.Rated(5.0),
                stopCount = 1,
                isScheduled = false
            )
        ),
        Fixture(
            label = "Green • Blank Icon • 4.9",
            offer = OfferRecord(
                id = "sim-green-plain",
                serviceTier = "Lyft",
                upfrontFare = 15.50,
                pickupMinutes = 5,
                pickupMiles = 1.8,
                pickupAddress = "Clayton & Concordia, St Louis",
                tripMinutes = 14,
                tripMiles = 6.2,
                dropoffAddress = "Delmar & Limit, St Louis",
                passengerRating = PassengerRating.Rated(4.9),
                stopCount = 0,
                isScheduled = false
            )
        ),
        Fixture(
            label = "Yellow • Scheduled • NEW • \$9",
            offer = OfferRecord(
                id = "sim-yellow-scheduled",
                serviceTier = "Lyft",
                upfrontFare = 9.25,
                pickupMinutes = 3,
                pickupMiles = 0.9,
                pickupAddress = "Des Peres, St Louis",
                tripMinutes = 6,
                tripMiles = 2.1,
                dropoffAddress = "Cote Brilliante & N Kingshighway, St Louis",
                passengerRating = PassengerRating.New,
                stopCount = 0,
                isScheduled = true
            )
        ),
        Fixture(
            label = "Red • Stop + Scheduled • Unknown",
            offer = OfferRecord(
                id = "sim-red-skull",
                serviceTier = "Lyft",
                upfrontFare = 11.50,
                pickupMinutes = 14,
                pickupMiles = 6.5,
                pickupAddress = "Manchester & Pointe, St Louis",
                tripMinutes = 22,
                tripMiles = 11.0,
                dropoffAddress = "Town & Four Dr & Town & Four Parkway Dr, St Louis",
                passengerRating = PassengerRating.Unknown,
                stopCount = 1,
                isScheduled = true
            )
        ),
        Fixture(
            label = "Dark Green • 2 Stops • 4.8",
            offer = OfferRecord(
                id = "sim-dark-green-2stops",
                serviceTier = "Comfort",
                upfrontFare = 42.00,
                pickupMinutes = 5,
                pickupMiles = 2.0,
                pickupAddress = "Clayton & Lindbergh, St Louis",
                tripMinutes = 26,
                tripMiles = 15.0,
                dropoffAddress = "Andrew & Manchester, St Louis",
                passengerRating = PassengerRating.Rated(4.8),
                stopCount = 2,
                isScheduled = false
            )
        )
    )
}