package com.sagrd.tasktally.presentation.componentes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

/** Dibuja un QR negro sobre blanco (también en tema oscuro, para que se pueda escanear). */
@Composable
fun QrCode(contenido: String, modifier: Modifier = Modifier) {
    val matrix = remember(contenido) { QRCodeWriter().encode(contenido, BarcodeFormat.QR_CODE, 0, 0) }
    Canvas(
        modifier = modifier
            .size(240.dp)
            .semantics { contentDescription = "Código QR de vinculación" }
    ) {
        val modulo = size.width / matrix.width
        drawRect(Color.White)
        for (x in 0 until matrix.width) {
            for (y in 0 until matrix.height) {
                if (matrix[x, y]) {
                    drawRect(Color.Black, Offset(x * modulo, y * modulo), Size(modulo, modulo))
                }
            }
        }
    }
}
