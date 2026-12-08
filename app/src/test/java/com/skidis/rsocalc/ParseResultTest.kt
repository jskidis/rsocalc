package com.skidis.rsocalc

import com.skidis.rsocalc.domain.ParseResult
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ParseResultTest {

    @Test
    fun `ParseResult Success holds parsed value`() {
        val result: ParseResult<Int> = ParseResult.Success(42)

        val success = assertIs<ParseResult.Success<Int>>(result)
        assertEquals(42, success.value)
    }

    @Test
    fun `ParseResult Failure holds failure reason`() {
        val result: ParseResult<Int> = ParseResult.Failure("missing token")

        val failure = assertIs<ParseResult.Failure>(result)
        assertEquals("missing token", failure.reason)
    }
}
