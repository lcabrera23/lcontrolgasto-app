package com.lcontrol.finanzas.database.converters

import androidx.room.TypeConverter
import java.time.LocalDate

/** Las fechas se guardan como epochDay (días desde 1970-01-01): exactas, ordenables y sin zona horaria. */
class Convertidores {
    @TypeConverter
    fun deEpochDay(valor: Long?): LocalDate? = valor?.let(LocalDate::ofEpochDay)

    @TypeConverter
    fun aEpochDay(fecha: LocalDate?): Long? = fecha?.toEpochDay()
}
