package com.example.ui.game

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chess.ChessPieceIcon
import com.example.chess.ChessPosition
import com.example.chess.PieceColor
import com.example.chess.Square
import com.example.ui.theme.BoardCaptureRing
import com.example.ui.theme.BoardCheckGlow
import com.example.ui.theme.BoardDarkSquare
import com.example.ui.theme.BoardFrameBrass
import com.example.ui.theme.BoardFrameWalnut
import com.example.ui.theme.BoardLastMoveDark
import com.example.ui.theme.BoardLastMoveLight
import com.example.ui.theme.BoardLegalDot
import com.example.ui.theme.BoardLightSquare
import com.example.ui.theme.BoardSelectedDark
import com.example.ui.theme.BoardSelectedLight

@Composable
fun ChessBoardView(
    position: ChessPosition,
    flipped: Boolean,
    selectedSquare: Square?,
    legalTargets: Set<Square>,
    lastMoveFrom: Square?,
    lastMoveTo: Square?,
    checkSquare: Square?,
    interactive: Boolean,
    onSquareClick: (Square) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = BoardFrameWalnut,
        border = BorderStroke(1.5.dp, BoardFrameBrass.copy(alpha = 0.72f)),
        shadowElevation = 10.dp,
        modifier = modifier.aspectRatio(1f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp)
                .clip(RoundedCornerShape(9.dp))
                .border(0.75.dp, BoardFrameBrass.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                for (displayRow in 0..7) {
                    val boardRow = if (flipped) 7 - displayRow else displayRow
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        for (displayCol in 0..7) {
                            val boardCol = if (flipped) 7 - displayCol else displayCol
                            val sq = Square(boardRow, boardCol)
                            val piece = position.pieceAt(sq)
                            val isLight = (boardRow + boardCol) % 2 == 0
                            val isSelected = selectedSquare == sq
                            val isLastMove = lastMoveFrom == sq || lastMoveTo == sq
                            val isLegal = sq in legalTargets
                            val isCheck = checkSquare == sq

                            val baseColor = when {
                                isSelected && isLight -> BoardSelectedLight
                                isSelected -> BoardSelectedDark
                                isLastMove && isLight -> BoardLastMoveLight
                                isLastMove -> BoardLastMoveDark
                                isLight -> BoardLightSquare
                                else -> BoardDarkSquare
                            }
                            val coordColor = if (isLight) BoardDarkSquare else BoardLightSquare
                            val pieceScale by animateFloatAsState(
                                targetValue = if (isSelected) 1.09f else 1f,
                                animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
                                label = "piece_scale"
                            )

                            val a11yLabel = buildString {
                                append(sq.toAlgebraic())
                                if (piece != null) {
                                    append(", ${piece.color.name.lowercase()} ${piece.type.name.lowercase()}")
                                } else {
                                    append(", empty")
                                }
                                if (isLegal) append(", legal destination")
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(baseColor)
                                    .then(
                                        if (isCheck) {
                                            Modifier.background(
                                                Brush.radialGradient(
                                                    colors = listOf(
                                                        BoardCheckGlow.copy(alpha = 0.95f),
                                                        BoardCheckGlow.copy(alpha = 0.35f),
                                                        Color.Transparent
                                                    )
                                                )
                                            )
                                        } else Modifier
                                    )
                                    .clickable(
                                        enabled = interactive,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = { onSquareClick(sq) }
                                    )
                                    .semantics { contentDescription = a11yLabel }
                                    .testTag("sq_${sq.toAlgebraic()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                // Rank label along left edge
                                if (displayCol == 0) {
                                    Text(
                                        text = "${8 - boardRow}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = coordColor.copy(alpha = 0.85f),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(start = 2.5.dp, top = 1.dp)
                                    )
                                }
                                // File label along bottom edge
                                if (displayRow == 7) {
                                    Text(
                                        text = "${'a' + boardCol}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = coordColor.copy(alpha = 0.85f),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(end = 2.5.dp, bottom = 0.5.dp)
                                    )
                                }

                                // Legal move empty square dot
                                if (isLegal && piece == null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize(0.32f)
                                            .clip(CircleShape)
                                            .background(BoardLegalDot)
                                    )
                                }

                                // Legal move capture ring
                                if (isLegal && piece != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize(0.90f)
                                            .clip(CircleShape)
                                            .border(3.5.dp, BoardCaptureRing, CircleShape)
                                    )
                                }

                                // Sculpted Staunton Piece
                                if (piece != null) {
                                    ChessPieceIcon(
                                        piece = piece,
                                        modifier = Modifier
                                            .fillMaxSize(0.86f)
                                            .scale(pieceScale)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
