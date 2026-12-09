package fr.multinfc.cartes.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.google.zxing.common.BitMatrix
import fr.multinfc.cartes.data.QrEncoder

@Composable
fun QrCodeImage(data: String, modifier: Modifier = Modifier) {
    val matrix = remember(data) { QrEncoder.encode(data) }
    Canvas(
        modifier
            .aspectRatio(1f)
            .semantics { contentDescription = "QR code de la carte de visite" },
    ) {
        drawQr(matrix)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawQr(matrix: BitMatrix) {
    val cell = size.minDimension / matrix.width
    drawRect(Color.White)
    val ink = Color(0xFF111111)
    for (y in 0 until matrix.height) {
        var x = 0
        while (x < matrix.width) {
            if (!matrix.get(x, y)) {
                x++
                continue
            }
            var end = x + 1
            while (end < matrix.width && matrix.get(end, y)) end++
            drawRect(
                color = ink,
                topLeft = Offset(x * cell, y * cell),
                size = Size((end - x) * cell + 0.6f, cell + 0.6f),
            )
            x = end
        }
    }
}
