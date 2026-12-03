package pe.pickadeli.tracking.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class LotNumberingTest {

    @Test
    fun format_usesDayMonthAndThreeDigitSequence() {
        assertEquals("L-0212-002", LotNumbering.format(LocalDate.of(2026, 12, 2), 2))
        assertEquals("L-0501-010", LotNumbering.format(LocalDate.of(2026, 1, 5), 10))
    }

    @Test
    fun next_countsClosuresOfThatDayAcrossAllProducts() {
        val lots = listOf(
            lot(1, "PRD-1001", date = TODAY),
            lot(2, "PRD-1002", date = TODAY),
            lot(3, "PRD-1001", date = TODAY), // mismo producto dos veces el mismo día
        )
        assertEquals("L-0212-004", LotNumbering.next(TODAY, lots))
    }

    @Test
    fun next_restartsEachDay() {
        val lots = listOf(lot(1, date = YESTERDAY), lot(2, date = YESTERDAY))
        assertEquals("L-0212-001", LotNumbering.next(TODAY, lots))
        assertEquals("L-0112-003", LotNumbering.next(YESTERDAY, lots))
    }

    @Test
    fun sampleData_lotNumbersAreCorrelativePerDay() {
        val numbers = SampleData.build(TODAY).lots.map { it.lotNumber }
        assertEquals(
            listOf(
                "L-3011-001", "L-3011-002", "L-3011-003", "L-3011-004", "L-3011-005",
                "L-0112-001", "L-0112-002", "L-0112-003", "L-0112-004", "L-0112-005",
                "L-0212-001", "L-0212-002",
            ),
            numbers,
        )
    }
}
