package com.example.chess

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BlackPieceFill
import com.example.ui.theme.BlackPieceOutline
import com.example.ui.theme.BlackPieceShade
import com.example.ui.theme.WhitePieceFill
import com.example.ui.theme.WhitePieceOutline
import com.example.ui.theme.WhitePieceShade

@Composable
fun ChessPieceIcon(
    piece: ChessPiece,
    modifier: Modifier = Modifier,
    size: Dp? = null
) {
    val sizedModifier = if (size != null) modifier.size(size) else modifier
    Canvas(modifier = sizedModifier) {
        drawChessPiece(piece)
    }
}

fun DrawScope.drawChessPiece(piece: ChessPiece) {
    val w = size.width
    val h = size.height
    val isWhite = piece.color == PieceColor.WHITE

    val fillBrush = Brush.verticalGradient(
        colors = if (isWhite) listOf(WhitePieceFill, WhitePieceShade) else listOf(BlackPieceFill, BlackPieceShade),
        startY = h * 0.08f,
        endY = h * 0.92f
    )
    val strokeColor = if (isWhite) WhitePieceOutline else BlackPieceOutline
    val detailColor = if (isWhite) Color(0xFF5D4B38) else Color(0xFFE1C794)
    val strokeWidth = (minOf(w, h) * 0.042f).coerceAtLeast(1.2f)
    val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

    // Subtle soft ground shadow for tactile depth
    drawOval(
        color = Color.Black.copy(alpha = 0.28f),
        topLeft = Offset(w * 0.17f, h * 0.855f),
        size = androidx.compose.ui.geometry.Size(w * 0.66f, h * 0.095f)
    )

    val path = Path()
    when (piece.type) {
        PieceType.PAWN -> {
            // Pedestal base
            path.moveTo(w * 0.22f, h * 0.88f)
            path.lineTo(w * 0.78f, h * 0.88f)
            path.quadraticTo(w * 0.76f, h * 0.74f, w * 0.62f, h * 0.66f)
            // Tapered stem
            path.quadraticTo(w * 0.56f, h * 0.54f, w * 0.58f, h * 0.44f)
            // Collar + head
            path.lineTo(w * 0.42f, h * 0.44f)
            path.quadraticTo(w * 0.44f, h * 0.54f, w * 0.38f, h * 0.66f)
            path.quadraticTo(w * 0.24f, h * 0.74f, w * 0.22f, h * 0.88f)
            path.close()
            drawPath(path, fillBrush)
            drawPath(path, strokeColor, style = stroke)

            // Collar bead
            drawRoundRect(
                brush = fillBrush,
                topLeft = Offset(w * 0.33f, h * 0.40f),
                size = androidx.compose.ui.geometry.Size(w * 0.34f, h * 0.07f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.04f, w * 0.04f)
            )
            drawRoundRect(
                color = strokeColor,
                topLeft = Offset(w * 0.33f, h * 0.40f),
                size = androidx.compose.ui.geometry.Size(w * 0.34f, h * 0.07f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.04f, w * 0.04f),
                style = stroke
            )

            // Spherical head
            drawCircle(
                brush = fillBrush,
                radius = w * 0.145f,
                center = Offset(w * 0.50f, h * 0.29f)
            )
            drawCircle(
                color = strokeColor,
                radius = w * 0.145f,
                center = Offset(w * 0.50f, h * 0.29f),
                style = stroke
            )
        }

        PieceType.ROOK -> {
            path.moveTo(w * 0.20f, h * 0.88f)
            path.lineTo(w * 0.80f, h * 0.88f)
            path.lineTo(w * 0.76f, h * 0.76f)
            path.lineTo(w * 0.67f, h * 0.70f)
            path.lineTo(w * 0.65f, h * 0.38f)
            path.lineTo(w * 0.74f, h * 0.30f)
            // Battlements
            path.lineTo(w * 0.74f, h * 0.16f)
            path.lineTo(w * 0.62f, h * 0.16f)
            path.lineTo(w * 0.62f, h * 0.24f)
            path.lineTo(w * 0.55f, h * 0.24f)
            path.lineTo(w * 0.55f, h * 0.16f)
            path.lineTo(w * 0.45f, h * 0.16f)
            path.lineTo(w * 0.45f, h * 0.24f)
            path.lineTo(w * 0.38f, h * 0.24f)
            path.lineTo(w * 0.38f, h * 0.16f)
            path.lineTo(w * 0.26f, h * 0.16f)
            path.lineTo(w * 0.26f, h * 0.30f)
            path.lineTo(w * 0.35f, h * 0.38f)
            path.lineTo(w * 0.33f, h * 0.70f)
            path.lineTo(w * 0.24f, h * 0.76f)
            path.close()
            drawPath(path, fillBrush)
            drawPath(path, strokeColor, style = stroke)

            // Architectural bands
            drawLine(detailColor, Offset(w * 0.34f, h * 0.39f), Offset(w * 0.66f, h * 0.39f), strokeWidth)
            drawLine(detailColor, Offset(w * 0.32f, h * 0.70f), Offset(w * 0.68f, h * 0.70f), strokeWidth)
            drawLine(detailColor, Offset(w * 0.25f, h * 0.78f), Offset(w * 0.75f, h * 0.78f), strokeWidth)
        }

        PieceType.KNIGHT -> {
            // Sculpted Staunton horse silhouette
            path.moveTo(w * 0.21f, h * 0.88f)
            path.lineTo(w * 0.79f, h * 0.88f)
            path.lineTo(w * 0.77f, h * 0.74f)
            // Back mane curve
            path.cubicTo(w * 0.79f, h * 0.48f, w * 0.73f, h * 0.24f, w * 0.56f, h * 0.17f)
            // Ear tip
            path.lineTo(w * 0.49f, h * 0.09f)
            path.lineTo(w * 0.44f, h * 0.20f)
            // Forehead & snout
            path.lineTo(w * 0.22f, h * 0.39f)
            path.quadraticTo(w * 0.17f, h * 0.48f, w * 0.25f, h * 0.53f)
            // Jaw line
            path.lineTo(w * 0.41f, h * 0.46f)
            path.quadraticTo(w * 0.39f, h * 0.56f, w * 0.26f, h * 0.74f)
            path.lineTo(w * 0.21f, h * 0.88f)
            path.close()
            drawPath(path, fillBrush)
            drawPath(path, strokeColor, style = stroke)

            // Base plinth line
            drawLine(detailColor, Offset(w * 0.24f, h * 0.77f), Offset(w * 0.76f, h * 0.77f), strokeWidth)
            // Eye & nostril accents
            drawCircle(detailColor, radius = w * 0.028f, center = Offset(w * 0.42f, h * 0.30f))
            drawCircle(detailColor, radius = w * 0.018f, center = Offset(w * 0.26f, h * 0.44f))
            // Subtle mane rib
            val mane = Path().apply {
                moveTo(w * 0.54f, h * 0.23f)
                cubicTo(w * 0.66f, h * 0.34f, w * 0.69f, h * 0.50f, w * 0.66f, h * 0.69f)
            }
            drawPath(mane, detailColor, style = Stroke(width = strokeWidth * 0.8f, cap = StrokeCap.Round))
        }

        PieceType.BISHOP -> {
            path.moveTo(w * 0.21f, h * 0.88f)
            path.lineTo(w * 0.79f, h * 0.88f)
            path.quadraticTo(w * 0.75f, h * 0.75f, w * 0.60f, h * 0.68f)
            path.quadraticTo(w * 0.56f, h * 0.56f, w * 0.61f, h * 0.49f)
            // Mitre silhouette
            path.cubicTo(w * 0.70f, h * 0.38f, w * 0.64f, h * 0.22f, w * 0.50f, h * 0.14f)
            path.cubicTo(w * 0.36f, h * 0.22f, w * 0.30f, h * 0.38f, w * 0.39f, h * 0.49f)
            path.quadraticTo(w * 0.44f, h * 0.56f, w * 0.40f, h * 0.68f)
            path.quadraticTo(w * 0.25f, h * 0.75f, w * 0.21f, h * 0.88f)
            path.close()
            drawPath(path, fillBrush)
            drawPath(path, strokeColor, style = stroke)

            // Finial sphere
            drawCircle(brush = fillBrush, radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.11f))
            drawCircle(color = strokeColor, radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.11f), style = stroke)

            // Mitre cleft & collar
            drawLine(detailColor, Offset(w * 0.52f, h * 0.24f), Offset(w * 0.61f, h * 0.36f), strokeWidth)
            drawLine(detailColor, Offset(w * 0.37f, h * 0.49f), Offset(w * 0.63f, h * 0.49f), strokeWidth)
            drawLine(detailColor, Offset(w * 0.32f, h * 0.76f), Offset(w * 0.68f, h * 0.76f), strokeWidth)
        }

        PieceType.QUEEN -> {
            // Sweeping base + 5-point royal crown
            path.moveTo(w * 0.20f, h * 0.88f)
            path.lineTo(w * 0.80f, h * 0.88f)
            path.lineTo(w * 0.76f, h * 0.74f)
            path.quadraticTo(w * 0.69f, h * 0.62f, w * 0.73f, h * 0.50f)
            path.lineTo(w * 0.84f, h * 0.27f)
            path.lineTo(w * 0.65f, h * 0.45f)
            path.lineTo(w * 0.66f, h * 0.19f)
            path.lineTo(w * 0.54f, h * 0.42f)
            path.lineTo(w * 0.50f, h * 0.15f)
            path.lineTo(w * 0.46f, h * 0.42f)
            path.lineTo(w * 0.34f, h * 0.19f)
            path.lineTo(w * 0.35f, h * 0.45f)
            path.lineTo(w * 0.16f, h * 0.27f)
            path.lineTo(w * 0.27f, h * 0.50f)
            path.quadraticTo(w * 0.31f, h * 0.62f, w * 0.24f, h * 0.74f)
            path.close()
            drawPath(path, fillBrush)
            drawPath(path, strokeColor, style = stroke)

            // Crown pearls
            listOf(
                Offset(w * 0.15f, h * 0.25f),
                Offset(w * 0.33f, h * 0.17f),
                Offset(w * 0.50f, h * 0.13f),
                Offset(w * 0.67f, h * 0.17f),
                Offset(w * 0.85f, h * 0.25f)
            ).forEach { pt ->
                drawCircle(brush = fillBrush, radius = w * 0.045f, center = pt)
                drawCircle(color = strokeColor, radius = w * 0.045f, center = pt, style = stroke)
            }

            // Base bands
            drawLine(detailColor, Offset(w * 0.27f, h * 0.69f), Offset(w * 0.73f, h * 0.69f), strokeWidth)
            drawLine(detailColor, Offset(w * 0.24f, h * 0.78f), Offset(w * 0.76f, h * 0.78f), strokeWidth)
        }

        PieceType.KING -> {
            // Cross finial
            drawLine(strokeColor, Offset(w * 0.50f, h * 0.06f), Offset(w * 0.50f, h * 0.26f), strokeWidth * 1.45f, cap = StrokeCap.Round)
            drawLine(strokeColor, Offset(w * 0.40f, h * 0.13f), Offset(w * 0.60f, h * 0.13f), strokeWidth * 1.45f, cap = StrokeCap.Round)

            // Regal body
            path.moveTo(w * 0.20f, h * 0.88f)
            path.lineTo(w * 0.80f, h * 0.88f)
            path.lineTo(w * 0.76f, h * 0.74f)
            path.cubicTo(w * 0.87f, h * 0.52f, w * 0.84f, h * 0.30f, w * 0.66f, h * 0.29f)
            path.quadraticTo(w * 0.56f, h * 0.29f, w * 0.50f, h * 0.37f)
            path.quadraticTo(w * 0.44f, h * 0.29f, w * 0.34f, h * 0.29f)
            path.cubicTo(w * 0.16f, h * 0.30f, w * 0.13f, h * 0.52f, w * 0.24f, h * 0.74f)
            path.close()
            drawPath(path, fillBrush)
            drawPath(path, strokeColor, style = stroke)

            // Center stem & crown bands
            drawLine(detailColor, Offset(w * 0.50f, h * 0.36f), Offset(w * 0.50f, h * 0.68f), strokeWidth)
            drawLine(detailColor, Offset(w * 0.26f, h * 0.68f), Offset(w * 0.74f, h * 0.68f), strokeWidth)
            drawLine(detailColor, Offset(w * 0.24f, h * 0.78f), Offset(w * 0.76f, h * 0.78f), strokeWidth)
        }
    }
}
