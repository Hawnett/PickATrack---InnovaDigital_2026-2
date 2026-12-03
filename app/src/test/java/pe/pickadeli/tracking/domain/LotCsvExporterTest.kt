package pe.pickadeli.tracking.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LotCsvExporterTest {

    private val sample = SampleData.build(TODAY).lots

    private fun firstRow(lots: List<Lot>) = LotCsvExporter.export(lots, catalog).split("\r\n")[1]

    @Test
    fun startsWithBom_usesSemicolonAndCrlf() {
        val csv = LotCsvExporter.export(sample, catalog)
        assertTrue(csv.startsWith("﻿"))
        val lines = csv.removePrefix("﻿").split("\r\n")
        assertEquals(sample.size + 2, lines.size) // cabecera + filas + "" tras el último \r\n
        assertEquals("", lines.last())
        assertEquals(LotCsvExporter.HEADERS.joinToString(";"), lines.first())
        assertEquals(20, LotCsvExporter.HEADERS.size)
    }

    @Test
    fun rowFormat_datesDecimalsAndStatus() {
        val pollo = sample.first { it.lotNumber == "L-0112-001" } // 295 paquetes con 31,5 kg
        assertEquals(
            "01/12/2026;07:35:18;PRD-1001;Pollo a la plancha (paquete 250 g);Línea 2;L-0112-001;paquetes;" +
                "280;295;31,5;kg;9,37;Rendimiento;El pollo rindió más de lo esperado;01/12/2026;09:05:47;295;;;" +
                "Con diferencias",
            firstRow(listOf(pollo)),
        )
    }

    @Test
    fun pendingRow_hasEmptyShipmentColumnsAndJoinedStatus() {
        val choclo = sample.first { it.lotNumber == "L-0212-002" }
        val cols = firstRow(listOf(choclo)).split(";")
        assertEquals(listOf("", "", "", "", ""), cols.subList(14, 19))
        assertEquals("Pendiente de carga · Con diferencias", cols[19])
    }

    @Test
    fun noInput_leavesInputAndYieldEmpty() {
        val cols = firstRow(listOf(lot(1))).split(";")
        assertEquals("", cols[9])
        assertEquals("kg", cols[10])
        assertEquals("", cols[11])
    }

    @Test
    fun quotesValuesWithSeparatorQuotesOrNewlines() {
        assertEquals("\"a;b\"", LotCsvExporter.escape("a;b"))
        assertEquals("\"dijo \"\"hola\"\"\"", LotCsvExporter.escape("dijo \"hola\""))
        assertEquals("\"línea 1\nlínea 2\"", LotCsvExporter.escape("línea 1\nlínea 2"))
        assertEquals("simple", LotCsvExporter.escape("simple"))
    }

    @Test
    fun protectsFreeTextAgainstFormulas() {
        listOf("=1+1", "+5", "-3", "@SUM(A1)", "\tx", "\rx").forEach {
            assertEquals("'$it", LotCsvExporter.protect(it))
        }
        assertEquals("Merma", LotCsvExporter.protect("Merma"))
        assertEquals("", LotCsvExporter.protect(""))
    }

    @Test
    fun protectionAndQuotingInFullRow() {
        val l = lot(1, produced = 300, reason = "Otro", notes = "=HYPERLINK(\"x\";\"y\")")
        val row = firstRow(listOf(l))
        assertTrue(row, row.contains(";Otro;\"'=HYPERLINK(\"\"x\"\";\"\"y\"\")\";"))
    }

    @Test
    fun fileName_usesIsoDate() {
        assertEquals("registros_lotes_2026-12-02.csv", LotCsvExporter.fileName(TODAY))
    }
}
