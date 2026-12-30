package com.example.ui.game

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.LastPage
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chess.BoardOutcome
import com.example.chess.ChessMove
import com.example.chess.ChessPiece
import com.example.chess.ChessPieceIcon
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.chess.Square
import com.example.data.ChessGame
import com.example.data.GameStatus
import com.example.ui.theme.AntiqueBrass
import com.example.ui.theme.BaizeEmerald
import com.example.ui.theme.TerracottaAlert

@Composable
fun GameScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit,
    onOpenRematch: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showResignDialog by remember { mutableStateOf(false) }
    var dismissedGameOverDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val lastMove = remember(uiState.lastMoveUci) { ChessMove.fromUci(uiState.lastMoveUci) }
    val game = uiState.game
    val isTerminal = if (uiState.isLocalMode) {
        uiState.localOutcome != BoardOutcome.ONGOING
    } else {
        game?.isTerminal() == true
    }

    // Reset dismissed state when a new local game begins
    LaunchedEffect(isTerminal) {
        if (!isTerminal) dismissedGameOverDialog = false
    }

    // Subtle haptic feedback on new moves
    LaunchedEffect(uiState.movesSan.size) {
        if (uiState.movesSan.isNotEmpty()) {
            val san = uiState.movesSan.last()
            haptic.performHapticFeedback(
                if (san.contains('+') || san.contains('#') || san.contains('x')) {
                    HapticFeedbackType.LongPress
                } else {
                    HapticFeedbackType.TextHandleMove
                }
            )
        }
    }

    val topColor = if (uiState.flipped) PieceColor.WHITE else PieceColor.BLACK
    val bottomColor = topColor.opposite()
    val topName = playerNameFor(uiState, viewModel.currentUserId, topColor)
    val bottomName = playerNameFor(uiState, viewModel.currentUserId, bottomColor)
    val isTopTurn = uiState.position.turn == topColor && !isTerminal &&
        (uiState.isLocalMode || game?.parsedStatus() == GameStatus.ACTIVE)
    val isBottomTurn = uiState.position.turn == bottomColor && !isTerminal &&
        (uiState.isLocalMode || game?.parsedStatus() == GameStatus.ACTIVE)

    val topClockMs = if (topColor == PieceColor.WHITE) uiState.whiteClockMs else uiState.blackClockMs
    val bottomClockMs = if (bottomColor == PieceColor.WHITE) uiState.whiteClockMs else uiState.blackClockMs
    val showClocks = !uiState.isLocalMode && (game?.timeControlSeconds ?: 0L) > 0L

    val boardInteractive = uiState.isViewingLive && !isTerminal && !uiState.isSubmittingMove &&
        (uiState.isLocalMode || game?.isPlayersTurn(viewModel.currentUserId) == true)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Clean minimal top header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("game_back_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to lobby",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (uiState.isLocalMode) "Pass & Play" else "Table ${game?.roomCode ?: viewModel.roomCode.orEmpty()}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = statusSubtitle(uiState, viewModel.currentUserId),
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            uiState.checkSquare != null -> TerracottaAlert
                            !uiState.isViewingLive -> AntiqueBrass
                            boardInteractive -> BaizeEmerald
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = viewModel::toggleFlip,
                    modifier = Modifier.testTag("flip_board_button")
                ) {
                    Icon(
                        Icons.Default.SwapVert,
                        contentDescription = "Flip board",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            when {
                uiState.isLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(14.dp))
                            Text(
                                "Connecting to table...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                uiState.errorMessage != null -> {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Table Unavailable", style = MaterialTheme.typography.headlineMedium)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    uiState.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(20.dp))
                                Button(onClick = onBack) { Text("Return to Lobby") }
                            }
                        }
                    }
                }

                else -> {
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                    ) {
                        val wideLayout = maxWidth >= 700.dp

                        if (wideLayout) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChessBoardView(
                                    position = uiState.displayedPosition,
                                    flipped = uiState.flipped,
                                    selectedSquare = if (uiState.isViewingLive) uiState.selectedSquare else null,
                                    legalTargets = if (uiState.isViewingLive) uiState.legalTargets else emptySet(),
                                    lastMoveFrom = if (uiState.isViewingLive) lastMove?.from else null,
                                    lastMoveTo = if (uiState.isViewingLive) lastMove?.to else null,
                                    checkSquare = uiState.checkSquare,
                                    interactive = boardInteractive,
                                    onSquareClick = viewModel::onSquareClicked,
                                    modifier = Modifier
                                        .fillMaxHeight(0.96f)
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    PlayerStrip(topName, topColor, uiState.displayedPosition, isTopTurn, topClockMs, showClocks)
                                    SidePanelContent(
                                        uiState = uiState,
                                        game = game,
                                        currentUserId = viewModel.currentUserId,
                                        isTerminal = isTerminal,
                                        onCopyCode = { copyRoomCode(context, it) },
                                        onShareCode = { shareRoomCode(context, it) },
                                        onCancelWaiting = { viewModel.cancelWaitingRoom(onBack) },
                                        onAcceptDraw = viewModel::acceptDraw,
                                        onDeclineDraw = viewModel::declineDraw,
                                        onStepReplay = viewModel::stepReplay,
                                        onJumpToPly = viewModel::jumpToPly,
                                        onOfferDraw = viewModel::offerDraw,
                                        onResignClick = { showResignDialog = true },
                                        onUndoLocal = viewModel::undoLocalMove,
                                        onResetLocal = viewModel::resetLocalGame,
                                        onToggleAutoFlip = viewModel::toggleAutoFlipLocal,
                                        onRematch = { viewModel.requestRematch(onOpenRematch) }
                                    )
                                    PlayerStrip(bottomName, bottomColor, uiState.displayedPosition, isBottomTurn, bottomClockMs, showClocks)
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 520.dp)
                                    .align(Alignment.Center),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                // Waiting room invite banner OR Draw offer banner
                                if (game != null && game.parsedStatus() == GameStatus.WAITING) {
                                    WaitingRoomBanner(
                                        roomCode = game.roomCode,
                                        timeControlLabel = game.timeControlLabel(),
                                        onCopy = { copyRoomCode(context, game.roomCode) },
                                        onShare = { shareRoomCode(context, game.roomCode) },
                                        onCancel = { viewModel.cancelWaitingRoom(onBack) }
                                    )
                                } else if (game != null && game.parsedStatus() == GameStatus.ACTIVE &&
                                    game.drawOfferBy.isNotBlank() && game.drawOfferBy != viewModel.currentUserId
                                ) {
                                    DrawOfferBanner(
                                        onAccept = viewModel::acceptDraw,
                                        onDecline = viewModel::declineDraw
                                    )
                                }

                                // Top Player Strip
                                PlayerStrip(topName, topColor, uiState.displayedPosition, isTopTurn, topClockMs, showClocks)

                                // Centerpiece Board
                                ChessBoardView(
                                    position = uiState.displayedPosition,
                                    flipped = uiState.flipped,
                                    selectedSquare = if (uiState.isViewingLive) uiState.selectedSquare else null,
                                    legalTargets = if (uiState.isViewingLive) uiState.legalTargets else emptySet(),
                                    lastMoveFrom = if (uiState.isViewingLive) lastMove?.from else null,
                                    lastMoveTo = if (uiState.isViewingLive) lastMove?.to else null,
                                    checkSquare = uiState.checkSquare,
                                    interactive = boardInteractive,
                                    onSquareClick = viewModel::onSquareClicked,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                )

                                // Bottom Player Strip
                                PlayerStrip(bottomName, bottomColor, uiState.displayedPosition, isBottomTurn, bottomClockMs, showClocks)

                                // Move History Tape + Scrubber
                                MoveHistoryBar(
                                    movesSan = uiState.movesSan,
                                    viewingPly = uiState.viewingPly,
                                    onStep = viewModel::stepReplay,
                                    onJump = viewModel::jumpToPly
                                )

                                // Bottom Action Dock
                                GameActionDock(
                                    isLocalMode = uiState.isLocalMode,
                                    isTerminal = isTerminal,
                                    game = game,
                                    currentUserId = viewModel.currentUserId,
                                    autoFlipLocal = uiState.autoFlipLocal,
                                    onOfferDraw = viewModel::offerDraw,
                                    onResignClick = { showResignDialog = true },
                                    onUndoLocal = viewModel::undoLocalMove,
                                    onResetLocal = viewModel::resetLocalGame,
                                    onToggleAutoFlip = viewModel::toggleAutoFlipLocal,
                                    onRematch = { viewModel.requestRematch(onOpenRematch) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Pawn Promotion Picker Dialog
    val pendingPromo = uiState.pendingPromotion
    if (pendingPromo != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissPromotion,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text("Promote Pawn", style = MaterialTheme.typography.headlineMedium)
            },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT).forEach { type ->
                        Surface(
                            onClick = { viewModel.confirmPromotion(type) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, AntiqueBrass.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .size(62.dp)
                                .testTag("promote_${type.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                ChessPieceIcon(ChessPiece(pendingPromo.color, type), size = 44.dp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::dismissPromotion) { Text("Cancel") }
            }
        )
    }

    // Resign Confirmation Dialog
    if (showResignDialog) {
        AlertDialog(
            onDismissRequest = { showResignDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Resign Match?", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Text(
                    "Your opponent will be declared the winner of this table.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResignDialog = false
                        viewModel.resign()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TerracottaAlert),
                    modifier = Modifier.testTag("confirm_resign_button")
                ) {
                    Text("Resign")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResignDialog = false }) { Text("Keep Playing") }
            }
        )
    }

    // Game Over Summary Dialog
    if (isTerminal && !dismissedGameOverDialog) {
        val (title, subtitle) = gameOverCopy(uiState, viewModel.currentUserId)
        AlertDialog(
            onDismissRequest = { dismissedGameOverDialog = true },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    ChessPieceIcon(ChessPiece(PieceColor.WHITE, PieceType.KING), size = 48.dp)
                    Spacer(Modifier.height(8.dp))
                    Text(title, style = MaterialTheme.typography.headlineMedium)
                }
            },
            text = {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                if (uiState.isLocalMode) {
                    Button(onClick = {
                        dismissedGameOverDialog = true
                        viewModel.resetLocalGame()
                    }) { Text("Play Again") }
                } else {
                    Button(
                        onClick = {
                            dismissedGameOverDialog = true
                            viewModel.requestRematch(onOpenRematch)
                        },
                        modifier = Modifier.testTag("rematch_dialog_button")
                    ) {
                        Text(if (game?.rematchGameId?.isNotBlank() == true) "Join Rematch" else "Rematch")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { dismissedGameOverDialog = true }) {
                    Text("Review Board")
                }
            }
        )
    }
}

@Composable
private fun SidePanelContent(
    uiState: GameUiState,
    game: ChessGame?,
    currentUserId: String,
    isTerminal: Boolean,
    onCopyCode: (String) -> Unit,
    onShareCode: (String) -> Unit,
    onCancelWaiting: () -> Unit,
    onAcceptDraw: () -> Unit,
    onDeclineDraw: () -> Unit,
    onStepReplay: (Int) -> Unit,
    onJumpToPly: (Int) -> Unit,
    onOfferDraw: () -> Unit,
    onResignClick: () -> Unit,
    onUndoLocal: () -> Unit,
    onResetLocal: () -> Unit,
    onToggleAutoFlip: () -> Unit,
    onRematch: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (game != null && game.parsedStatus() == GameStatus.WAITING) {
            WaitingRoomBanner(
                roomCode = game.roomCode,
                timeControlLabel = game.timeControlLabel(),
                onCopy = { onCopyCode(game.roomCode) },
                onShare = { onShareCode(game.roomCode) },
                onCancel = onCancelWaiting
            )
        } else if (game != null && game.parsedStatus() == GameStatus.ACTIVE &&
            game.drawOfferBy.isNotBlank() && game.drawOfferBy != currentUserId
        ) {
            DrawOfferBanner(onAccept = onAcceptDraw, onDecline = onDeclineDraw)
        }
        MoveHistoryBar(
            movesSan = uiState.movesSan,
            viewingPly = uiState.viewingPly,
            onStep = onStepReplay,
            onJump = onJumpToPly
        )
        GameActionDock(
            isLocalMode = uiState.isLocalMode,
            isTerminal = isTerminal,
            game = game,
            currentUserId = currentUserId,
            autoFlipLocal = uiState.autoFlipLocal,
            onOfferDraw = onOfferDraw,
            onResignClick = onResignClick,
            onUndoLocal = onUndoLocal,
            onResetLocal = onResetLocal,
            onToggleAutoFlip = onToggleAutoFlip,
            onRematch = onRematch
        )
    }
}

@Composable
private fun WaitingRoomBanner(
    roomCode: String,
    timeControlLabel: String,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onCancel: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, AntiqueBrass.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        "WAITING FOR OPPONENT",
                        style = MaterialTheme.typography.labelSmall,
                        color = AntiqueBrass
                    )
                    Text(
                        roomCode,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        "$timeControlLabel · Share this code to play",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(onClick = onCopy, modifier = Modifier.testTag("copy_room_code_button")) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy code", tint = AntiqueBrass)
                    }
                    IconButton(onClick = onShare, modifier = Modifier.testTag("share_room_code_button")) {
                        Icon(Icons.Default.Share, contentDescription = "Share code", tint = AntiqueBrass)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onCancel) {
                Text("Cancel Table", color = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}

@Composable
private fun DrawOfferBanner(
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BaizeEmerald),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Opponent offers a draw",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onDecline) { Text("Decline") }
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = BaizeEmerald),
                modifier = Modifier.height(48.dp)
            ) { Text("Accept") }
        }
    }
}

@Composable
private fun PlayerStrip(
    name: String,
    color: PieceColor,
    position: com.example.chess.ChessPosition,
    isActiveTurn: Boolean,
    clockMs: Long,
    showClock: Boolean
) {
    val captured = remember(position, color) { position.capturedBy(color) }
    val balanceForWhite = remember(position) { position.materialBalanceForWhite() }
    val advantage = if (color == PieceColor.WHITE) balanceForWhite else -balanceForWhite
    val isLowClock = showClock && clockMs in 1L..20_000L

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    if (isActiveTurn) 1.5.dp else 1.dp,
                    if (isActiveTurn) BaizeEmerald else MaterialTheme.colorScheme.outline,
                    RoundedCornerShape(10.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            ChessPieceIcon(ChessPiece(color, PieceType.KING), size = 26.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isActiveTurn) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(BaizeEmerald)
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(18.dp)
            ) {
                captured.take(10).forEach { pType ->
                    ChessPieceIcon(ChessPiece(color.opposite(), pType), size = 14.dp)
                }
                if (advantage > 0) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "+$advantage",
                        style = MaterialTheme.typography.labelSmall,
                        color = AntiqueBrass
                    )
                }
            }
        }
        if (showClock) {
            Surface(
                color = when {
                    isLowClock -> MaterialTheme.colorScheme.tertiaryContainer
                    isActiveTurn -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surface
                },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    when {
                        isLowClock -> TerracottaAlert
                        isActiveTurn -> AntiqueBrass
                        else -> MaterialTheme.colorScheme.outline
                    }
                )
            ) {
                Text(
                    text = formatClock(clockMs),
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = MaterialTheme.typography.labelMedium.fontFamily),
                    fontWeight = FontWeight.Bold,
                    color = when {
                        isLowClock -> TerracottaAlert
                        isActiveTurn -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun MoveHistoryBar(
    movesSan: List<String>,
    viewingPly: Int,
    onStep: (Int) -> Unit,
    onJump: (Int) -> Unit
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(movesSan.size) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            IconButton(
                onClick = { onJump(0) },
                enabled = viewingPly > 0
            ) {
                Icon(Icons.Default.FirstPage, contentDescription = "First move", modifier = Modifier.size(20.dp))
            }
            IconButton(
                onClick = { onStep(-1) },
                enabled = viewingPly > 0
            ) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous move", modifier = Modifier.size(22.dp))
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (movesSan.isEmpty()) {
                    Text(
                        text = "Moves will appear here",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    movesSan.forEachIndexed { idx, san ->
                        val ply = idx + 1
                        val isCurrent = viewingPly == ply
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (idx % 2 == 0) {
                                Text(
                                    text = "${idx / 2 + 1}.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 2.dp)
                                )
                            }
                            Text(
                                text = san,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent
                                    )
                                    .clickable { onJump(ply) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
            IconButton(
                onClick = { onStep(1) },
                enabled = viewingPly < movesSan.size
            ) {
                Icon(Icons.Default.ChevronRight, contentDescription = "Next move", modifier = Modifier.size(22.dp))
            }
            IconButton(
                onClick = { onJump(movesSan.size) },
                enabled = viewingPly < movesSan.size
            ) {
                Icon(Icons.Default.LastPage, contentDescription = "Live position", modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun GameActionDock(
    isLocalMode: Boolean,
    isTerminal: Boolean,
    game: ChessGame?,
    currentUserId: String,
    autoFlipLocal: Boolean,
    onOfferDraw: () -> Unit,
    onResignClick: () -> Unit,
    onUndoLocal: () -> Unit,
    onResetLocal: () -> Unit,
    onToggleAutoFlip: () -> Unit,
    onRematch: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isLocalMode) {
            DockActionButton(
                icon = Icons.AutoMirrored.Filled.Undo,
                label = "Undo",
                onClick = onUndoLocal,
                modifier = Modifier.weight(1f).testTag("local_undo_button")
            )
            DockActionButton(
                icon = Icons.Default.ScreenRotation,
                label = if (autoFlipLocal) "Auto-Flip On" else "Auto-Flip",
                active = autoFlipLocal,
                onClick = onToggleAutoFlip,
                modifier = Modifier.weight(1f).testTag("local_autoflip_button")
            )
            DockActionButton(
                icon = Icons.Default.Refresh,
                label = "New Game",
                onClick = onResetLocal,
                modifier = Modifier.weight(1f).testTag("local_reset_button")
            )
        } else if (isTerminal) {
            Button(
                onClick = onRematch,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("dock_rematch_button")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (game?.rematchGameId?.isNotBlank() == true) "Join Rematch Room" else "Request Rematch")
            }
        } else if (game?.parsedStatus() == GameStatus.ACTIVE) {
            val drawOfferedByMe = game.drawOfferBy == currentUserId
            DockActionButton(
                icon = Icons.Default.Handshake,
                label = if (drawOfferedByMe) "Draw Sent" else "Offer Draw",
                enabled = game.drawOfferBy.isBlank(),
                onClick = onOfferDraw,
                modifier = Modifier.weight(1f).testTag("offer_draw_button")
            )
            DockActionButton(
                icon = Icons.Default.Flag,
                label = "Resign",
                tint = TerracottaAlert,
                onClick = onResignClick,
                modifier = Modifier.weight(1f).testTag("resign_button")
            )
        }
    }
}

@Composable
private fun DockActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    val contentTint = if (active) MaterialTheme.colorScheme.primary else tint
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier.height(48.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = contentTint.copy(alpha = if (enabled) 1f else 0.4f),
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentTint.copy(alpha = if (enabled) 1f else 0.4f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun playerNameFor(state: GameUiState, uid: String, color: PieceColor): String {
    if (state.isLocalMode) return if (color == PieceColor.WHITE) "White" else "Black"
    val game = state.game ?: return if (color == PieceColor.WHITE) "White" else "Black"
    return if (color == PieceColor.WHITE) {
        game.whiteName.ifBlank { "Open seat" }
    } else {
        game.blackName.ifBlank { "Open seat" }
    }
}

private fun statusSubtitle(state: GameUiState, uid: String): String {
    if (!state.isViewingLive) return "Reviewing move ${state.viewingPly}/${state.movesSan.size}"
    if (state.isLocalMode) {
        return when (state.localOutcome) {
            BoardOutcome.CHECKMATE -> "Checkmate · ${if (state.localWinner == PieceColor.WHITE) "White" else "Black"} wins"
            BoardOutcome.STALEMATE -> "Stalemate · Draw"
            BoardOutcome.DRAW_INSUFFICIENT -> "Draw · Insufficient material"
            BoardOutcome.DRAW_FIFTY -> "Draw · 50-move rule"
            BoardOutcome.ONGOING -> {
                val side = if (state.position.turn == PieceColor.WHITE) "White" else "Black"
                if (state.checkSquare != null) "$side is in check" else "$side to move"
            }
        }
    }
    val game = state.game ?: return "Loading..."
    return when (game.parsedStatus()) {
        GameStatus.WAITING -> "Waiting for opponent to join"
        GameStatus.ACTIVE -> {
            if (state.checkSquare != null) {
                if (game.isPlayersTurn(uid)) "You are in check!" else "Opponent is in check"
            } else {
                if (game.isPlayersTurn(uid)) "Your turn to move" else "Opponent is thinking..."
            }
        }
        GameStatus.CHECKMATE -> "Checkmate"
        GameStatus.STALEMATE -> "Draw by stalemate"
        GameStatus.DRAW_AGREED -> "Draw by agreement"
        GameStatus.DRAW_FIFTY -> "Draw by 50-move rule"
        GameStatus.DRAW_REPETITION -> "Draw by repetition"
        GameStatus.DRAW_INSUFFICIENT -> "Draw · insufficient material"
        GameStatus.RESIGNED -> "Match resigned"
        GameStatus.TIMEOUT -> "Won on time"
        GameStatus.ABANDONED -> "Match abandoned"
    }
}

private fun gameOverCopy(state: GameUiState, uid: String): Pair<String, String> {
    if (state.isLocalMode) {
        return when (state.localOutcome) {
            BoardOutcome.CHECKMATE -> "Checkmate!" to "${if (state.localWinner == PieceColor.WHITE) "White" else "Black"} wins the board."
            BoardOutcome.STALEMATE -> "Stalemate" to "No legal moves remain — the game is drawn."
            BoardOutcome.DRAW_INSUFFICIENT -> "Draw" to "Insufficient material to checkmate."
            BoardOutcome.DRAW_FIFTY -> "Draw" to "50 moves played without a capture or pawn push."
            else -> "Game Over" to ""
        }
    }
    val game = state.game ?: return "Game Over" to ""
    val title = when {
        game.winnerId == "DRAW" -> "Match Drawn"
        game.winnerId == uid -> "Victory!"
        else -> "Defeat"
    }
    val reason = when (game.parsedStatus()) {
        GameStatus.CHECKMATE -> "By checkmate."
        GameStatus.RESIGNED -> if (game.winnerId == uid) "Your opponent resigned." else "You resigned the match."
        GameStatus.TIMEOUT -> if (game.winnerId == uid) "Your opponent ran out of time." else "Your clock reached zero."
        GameStatus.STALEMATE -> "Drawn by stalemate."
        GameStatus.DRAW_AGREED -> "Players agreed to a draw."
        GameStatus.DRAW_INSUFFICIENT -> "Insufficient material."
        GameStatus.DRAW_FIFTY -> "50-move rule draw."
        else -> "Match complete."
    }
    return title to reason
}

private fun formatClock(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    return "%d:%02d".format(mins, secs)
}

private fun copyRoomCode(context: Context, roomCode: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("Gambit Club Room Code", roomCode))
}

private fun shareRoomCode(context: Context, roomCode: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, "Play chess with me in Gambit Club! Join room code: $roomCode")
    }
    context.startActivity(Intent.createChooser(intent, "Invite a friend to play"))
}
