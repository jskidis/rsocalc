package com.skidis.rsocalc.parser

import com.skidis.rsocalc.domain.ParseResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyftOfferParserStopCountTest {

    @Test
    fun `queued offer without stop badge does not inflate stopCount from active ride legs`() {
        val nodes = listOf(
            "Reject ride",
            "Add to queue",
            "$41.06",
            "$53.55/hr est. rate for this ride",
            "8 min • 2.9 mi",
            "Ballwin Commons & Leslie, Ballwin",
            "38 min • 29.6 mi",
            "St Robert & St Thomas, East St Louis",
            "Rider is usually ready at pickup",
            "Jayla",
            "4.9",
            "Lyft",
            "Add",
            "4 min • 2.7 mi",
            "Drop off Jason",
            "0"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue(result is ParseResult.Success)
        val record = (result as ParseResult.Success).offer

        assertEquals(0, record.stopCount)
        assertEquals(38, record.tripMinutes)
        assertEquals(29.6, record.tripMiles, 0.01)
        assertEquals("Ballwin Commons & Leslie, Ballwin", record.pickupAddress)
        assertEquals("St Robert & St Thomas, East St Louis", record.dropoffAddress)
    }

    @Test
    fun `queued offer with explicit stop badge preserves stopCount`() {
        val nodes = listOf(
            "Reject ride",
            "Add to queue",
            "$9.00",
            "Incl. $1 bonus",
            "$67.50/hr est. rate for this ride",
            "4 min • 1.1 mi",
            "Richmond & S Big Bend, St Louis",
            "4 min • 0.9 mi",
            "Ride has 1 stop",
            "Fast",
            "4.7",
            "Lyft",
            "Add",
            "2 min • 0.4 mi",
            "Drop off Sam"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue(result is ParseResult.Success)
        val record = (result as ParseResult.Success).offer

        assertEquals(1, record.stopCount)
        assertEquals(4, record.tripMinutes)
        assertEquals(0.9, record.tripMiles, 0.01)
    }

    @Test
    fun `missing dropoff address does not fabricate stopCount`() {
        val nodes = listOf(
            "Reject ride",
            "$15.00",
            "5 min • 1.2 mi",
            "Lindell & N Newstead, St Louis",
            "12 min • 5.0 mi",
            "5.0",
            "Lyft",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue(result is ParseResult.Success)
        val record = (result as ParseResult.Success).offer

        assertEquals("Unknown Dropoff", record.dropoffAddress)
        assertEquals(0, record.stopCount)
    }

    @Test
    fun `multiple stops badge inside offer slice sets count to at least two`() {
        val nodes = listOf(
            "Reject ride",
            "$19.50",
            "3 min • 0.8 mi",
            "S Grand & Arsenal, St Louis",
            "18 min • 6.4 mi",
            "Tower Grove & Magnolia, St Louis",
            "Includes multiple stops",
            "4.8",
            "Lyft",
            "Accept"
        )

        val result = LyftOfferParser.parse(nodes)
        assertTrue(result is ParseResult.Success)
        val record = (result as ParseResult.Success).offer

        assertTrue(record.stopCount >= 2)
    }
}