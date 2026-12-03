package pe.pickadeli.tracking.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ValidationTest {

    @Test
    fun quantity_emptyOrBlank() {
        assertEquals(Parsed.Empty, Validation.parseQuantity(""))
        assertEquals(Parsed.Empty, Validation.parseQuantity("   "))
    }

    @Test
    fun quantity_invalid() {
        listOf("-1", "1.5", "1,5", "abc", "12a", "+5", "1 000").forEach {
            assertEquals("'$it'", Parsed.Invalid, Validation.parseQuantity(it))
        }
    }

    @Test
    fun quantity_zeroAndNoUpperLimit() {
        assertEquals(Parsed.Valid(0), Validation.parseQuantity("0"))
        assertEquals(Parsed.Valid(280), Validation.parseQuantity(" 280 "))
        assertEquals(Parsed.Valid(1_000_000), Validation.parseQuantity("1000000"))
    }

    @Test
    fun decimal_acceptsCommaOrDot() {
        assertEquals(Parsed.Valid(30.5), Validation.parsePositiveDecimal("30,5"))
        assertEquals(Parsed.Valid(30.5), Validation.parsePositiveDecimal("30.5"))
        assertEquals(Parsed.Valid(30.0), Validation.parsePositiveDecimal("30"))
        assertEquals(Parsed.Valid(0.5), Validation.parsePositiveDecimal(",5"))
    }

    @Test
    fun decimal_emptyIsOptional() {
        assertEquals(Parsed.Empty, Validation.parsePositiveDecimal(" "))
    }

    @Test
    fun decimal_mustBeGreaterThanZero() {
        listOf("0", "0,0", "-3", "abc", "1,2,3", ",", "1e3").forEach {
            assertEquals("'$it'", Parsed.Invalid, Validation.parsePositiveDecimal(it))
        }
    }
}
