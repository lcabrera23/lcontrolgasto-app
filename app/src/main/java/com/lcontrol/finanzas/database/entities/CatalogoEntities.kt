@file:UseSerializers(FechaSerializer::class)

package com.lcontrol.finanzas.database.entities

import com.lcontrol.finanzas.database.converters.FechaSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.lcontrol.finanzas.domain.model.TipoCategoria
import java.util.UUID

@Entity(
    tableName = "categoria",
    indices = [
        Index(value = ["uuid"], unique = true),
        Index(value = ["nombre", "tipo"], unique = true),
    ],
)
@Serializable
data class CategoriaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = UUID.randomUUID().toString(),
    @ColumnInfo(collate = ColumnInfo.NOCASE) val nombre: String,
    val tipo: TipoCategoria,
    /** Nombre de icono Material (p. ej. "Home"); la UI lo resuelve. */
    val icono: String? = null,
    val colorArgb: Long? = null,
    val activa: Boolean = true,
    val creadoEn: Long,
    val actualizadoEn: Long,
)

/** Persona o entidad a la que se le paga (Juan, Samara, Credicefi…). Separada de la categoría. */
@Entity(
    tableName = "beneficiario",
    indices = [
        Index(value = ["uuid"], unique = true),
        Index(value = ["nombre"], unique = true),
    ],
)
@Serializable
data class BeneficiarioEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = UUID.randomUUID().toString(),
    @ColumnInfo(collate = ColumnInfo.NOCASE) val nombre: String,
    val telefono: String? = null,
    val notas: String? = null,
    val activo: Boolean = true,
    val creadoEn: Long,
    val actualizadoEn: Long,
)
