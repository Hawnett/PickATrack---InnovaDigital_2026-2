package pe.pickadeli.tracking.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminRecordsTest {

    @Test
    fun row_pendingWithProductionDiff() {
        val lot = lot(1, produced = 300, time = "07:45:20").copy(lotNumber = "L-0212-001")
        val r = AdminRecords.row(lot, catalog)
        assertEquals("Pollo a la plancha (paquete 250 g)", r.name)
        assertEquals("PRD-1001 · Cierre 02/12/2026 · 07:45 · Lote L-0212-001", r.line)
        assertEquals("280", r.expected)
        assertEquals("300", r.real)
        assertTrue(r.realDiffers)
        assertEquals("—", r.shipped)
        assertFalse(r.shippedDiffers)
    }

    @Test
    fun row_shippedWithDiff() {
        val r = AdminRecords.row(lot(1, code = "PRD-1004", shipment = ship(148)), catalog)
        assertFalse(r.realDiffers)
        assertEquals("148", r.shipped)
        assertTrue(r.shippedDiffers)
    }

    @Test
    fun export_emptyOrFile() {
        assertEquals(
            CsvExport.Nothing("No hay registros para exportar con estos filtros."),
            AdminRecords.export(emptyList(), catalog, TODAY),
        )
        val sample = SampleData.build(TODAY)
        val filtered = LotQueries.filter(sample.lots, LotFilter(query = "prd-1003"), catalog)
        val file = AdminRecords.export(filtered, catalog, TODAY) as CsvExport.File
        assertEquals("registros_lotes_2026-12-02.csv", file.fileName)
        assertEquals(2, file.rows)
        assertTrue(file.content.startsWith("﻿Fecha cierre;Hora cierre;"))
        // Cabecera + 2 filas, cada una terminada en \r\n.
        assertEquals(3, file.content.split("\r\n").count { it.isNotEmpty() })
    }

    @Test
    fun isFiltered() {
        assertFalse(AdminRecords.isFiltered(LotFilter()))
        assertTrue(AdminRecords.isFiltered(LotFilter(query = "x")))
        assertTrue(AdminRecords.isFiltered(LotFilter(status = StatusFilter.PENDING)))
        assertEquals("de 12 en total", AdminRecords.totalLabel(12))
    }
}
