package pe.pickadeli.tracking.domain

import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** Fecha de hoy según el reloj inyectado (permite fijar la fecha en pruebas). */
fun Clock.today(): LocalDate = LocalDate.now(this)

/** Hora actual con segundos, sin fracciones. */
fun Clock.nowTime(): LocalTime = LocalTime.now(this).truncatedTo(ChronoUnit.SECONDS)
