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
            label = "Dark Green • 1 Stop • 5.0 • 20% bonus",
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
                dropoffAreaStatus = "20% bonus",
                isRiderVerified = true,
                passengerRating = PassengerRating.Rated(5.0),
                stopCount = 1,
                isScheduled = false
            )
        ),
        Fixture(
            label = "Green • Blank Icon • 4.9 • Busy + 5 last",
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
                dropoffAreaStatus = "Busy",
                riderStatus = "5 stars last",
                isRiderVerified = true,
                passengerRating = PassengerRating.Rated(4.9),
                stopCount = 0,
                isScheduled = false
            )
        ),
        Fixture(
            label = "Yellow • Scheduled • NEW • Ready + Not Verified",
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
                riderStatus = "Usually ready",
                isRiderVerified = false,
                passengerRating = PassengerRating.New,
                stopCount = 0,
                isScheduled = true
            )
        ),
        Fixture(
            label = "Red • Stop + Scheduled • Unknown • Blank",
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
                isRiderVerified = true,
                passengerRating = PassengerRating.Unknown,
                stopCount = 1,
                isScheduled = true
            )
        ),
        Fixture(
            label = "Dark Green • 2 Stops • 4.8 • Busy + Not Verified",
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
                dropoffAreaStatus = "Busy",
                isRiderVerified = false,
                passengerRating = PassengerRating.Rated(4.8),
                stopCount = 2,
                isScheduled = false
            )
        ),
        Fixture(
            label = "Orange Blank • Blank Icon • 4.7 • 4 Star Last",
            offer = OfferRecord(
                id = "sim-orange-plain",
                serviceTier = "Comfort",
                upfrontFare = 20.00,
                pickupMinutes = 5,
                pickupMiles = 2.0,
                pickupAddress = "Cedar Point & Pineycliff, Ballwin",
                tripMinutes = 13,
                tripMiles = 7.5,
                dropoffAddress = "Harwood & Manchester, St Louis",
                dropoffAreaStatus = "Busy",
                riderStatus = "4 stars last",
                isRiderVerified = false,
                passengerRating = PassengerRating.Rated(4.7),
                stopCount = 0,
                isScheduled = false
            )
        )
    )
}