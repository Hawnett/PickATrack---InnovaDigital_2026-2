package pe.pickadeli.tracking.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatsTest {

    @Test
    fun dateAndTime() {
        assertEquals("02/12/2026", Formats.date(TODAY))
        assertEquals("08:00:08", Formats.time(t("08:00:08")))
        assertEquals("08:00", Formats.shortTime(t("08:00:08")))
        assertEquals("02/12/2026 · 08:00", Formats.dateTime(TODAY, t("08:00:59")))
    }

    @Test
    fun decimals_commaMaxTwoNoThousands() {
        assertEquals("9,33", Formats.decimal(280 / 30.0))
        assertEquals("30", Formats.decimal(30.0))
        assertEquals("31,5", Formats.decimal(31.5))
        assertEquals("1234,57", Formats.decimal(1234.567))
        assertEquals("0", Formats.decimal(0.0))
    }

    @Test
    fun signedUsesTypographicMinus() {
        assertEquals("+20", Formats.signed(20))
        assertEquals("−5", Formats.signed(-5))
        assertEquals("0", Formats.signed(0))
    }

    @Test
    fun yieldText() {
        val pollo = product("PRD-1001")
        // 295 / 30 = 9,833… → 9,83; plan 280 / 30 = 9,333… → 9,33
        assertEquals("9,83 paquetes por kg (plan: 9,33)", Yield.describe(295, 30.0, 280, pollo))
        assertEquals("9,37 paquetes por kg (plan: 9,33)", Yield.describe(295, 31.5, 280, pollo))
        assertEquals("Plan: 30 kg → 280 paquetes.", Yield.planHint(pollo))
    }
}
