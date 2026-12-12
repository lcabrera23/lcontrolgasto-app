package com.lcontrol.finanzas.features.asistente

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/**
 * Convierte la respuesta en texto enriquecido: **negrita**, _cursiva_ e importes RD$ destacados
 * (en [colorNegativo] si llevan signo menos). No interpreta enlaces ni HTML.
 */
object TextoFinanciero {

    private val TOKENS = Regex("""\*\*(.+?)\*\*|(?<![\w])_(.+?)_(?![\w])|(-?RD\$\s?-?[\d,]+(?:\.\d{1,2})?)""")

    fun formatear(texto: String, colorImporte: Color, colorNegativo: Color): AnnotatedString = buildAnnotatedString {
        var i = 0
        for (m in TOKENS.findAll(texto)) {
            append(texto.substring(i, m.range.first))
            val (negrita, cursiva, importe) = m.destructured
            when {
                negrita.isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                    append(formatear(negrita, colorImporte, colorNegativo))
                }
                cursiva.isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(cursiva) }
                else -> withStyle(
                    SpanStyle(
                        fontWeight = FontWeight.SemiBold,
                        color = if (importe.startsWith("-")) colorNegativo else colorImporte,
                    ),
                ) { append(importe) }
            }
            i = m.range.last + 1
        }
        append(texto.substring(i))
    }
}
