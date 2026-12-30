package com.example.ui.lobby

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.chess.ChessPiece
import com.example.chess.ChessPieceIcon
import com.example.chess.PieceColor
import com.example.chess.PieceType
import com.example.data.ChessGame
import com.example.data.GameStatus
import com.example.data.PlayerProfile
import com.example.data.UiState
import com.example.ui.theme.AntiqueBrass
import com.example.ui.theme.BaizeEmerald
import com.example.ui.theme.EspressoVoid

private enum class LobbyTab(val label: String) {
    PLAY("Play"),
    MATCHES("Matches"),
    CLUB("Club")
}

@Composable
fun LobbyScreen(
    viewModel: LobbyViewModel,
    onOpenOnlineGame: (String) -> Unit,
    onOpenPassAndPlay: () -> Unit,
    onSignOut: () -> Unit
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val publicTablesState by viewModel.publicTablesState.collectAsStateWithLifecycle()
    val myGamesState by viewModel.myGamesState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(LobbyTab.PLAY) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var showEditNameDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val myGames = (myGamesState as? UiState.Success)?.data.orEmpty()
    val openTables = (publicTablesState as? UiState.Success)?.data.orEmpty()
        .filter { it.creatorId != viewModel.currentUserId }
    val activeCount = remember(myGames) { myGames.count { !it.isTerminal() } }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        LobbyTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = when (tab) {
                                            LobbyTab.PLAY -> if (selected) Icons.Filled.PlayArrow else Icons.Outlined.PlayArrow
                                            LobbyTab.MATCHES -> if (selected) Icons.Filled.History else Icons.Outlined.History
                                            LobbyTab.CLUB -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
                                        },
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = if (tab == LobbyTab.MATCHES && activeCount > 0) "Matches ($activeCount)" else tab.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(vertical = 8.dp)
                    ) {
                        LobbyTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = when (tab) {
                                            LobbyTab.PLAY -> if (selected) Icons.Filled.PlayArrow else Icons.Outlined.PlayArrow
                                            LobbyTab.MATCHES -> if (selected) Icons.Filled.History else Icons.Outlined.History
                                            LobbyTab.CLUB -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
                                        },
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    when (selectedTab) {
                        LobbyTab.PLAY -> PlayLobbyTab(
                            currentUserId = viewModel.currentUserId,
                            profile = profile,
                            myActiveGames = myGames.filter { !it.isTerminal() },
                            openTablesState = publicTablesState,
                            openTables = openTables,
                            isBusy = isBusy,
                            onCreateTableClick = { showCreateSheet = true },
                            onJoinCodeClick = { showJoinDialog = true },
                            onPassAndPlayClick = onOpenPassAndPlay,
                            onJoinPublicTable = { code ->
                                viewModel.joinGame(code, onJoined = onOpenOnlineGame)
                            },
                            onResumeGame = onOpenOnlineGame
                        )

                        LobbyTab.MATCHES -> MatchesTab(
                            currentUserId = viewModel.currentUserId,
                            myGamesState = myGamesState,
                            myGames = myGames,
                            onOpenGame = onOpenOnlineGame,
                            onCancelWaiting = viewModel::cancelWaitingGame,
                            onCreateTableClick = { showCreateSheet = true }
                        )

                        LobbyTab.CLUB -> ClubProfileTab(
                            profile = profile,
                            myGames = myGames,
                            onEditName = { showEditNameDialog = true },
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        CreateGameSheet(
            isBusy = isBusy,
            onDismiss = { if (!isBusy) showCreateSheet = false },
            onCreate = { preset, side, isPublic ->
                viewModel.createGame(preset, side, isPublic) { code ->
                    showCreateSheet = false
                    onOpenOnlineGame(code)
                }
            }
        )
    }

    if (showJoinDialog) {
        JoinByCodeDialog(
            isBusy = isBusy,
            onDismiss = { if (!isBusy) showJoinDialog = false },
            onJoin = { code ->
                viewModel.joinGame(code) { joinedCode ->
                    showJoinDialog = false
                    onOpenOnlineGame(joinedCode)
                }
            }
        )
    }

    if (showEditNameDialog) {
        EditDisplayNameDialog(
            initialName = profile?.displayName ?: "Club Player",
            onDismiss = { showEditNameDialog = false },
            onSave = { newName ->
                viewModel.updateDisplayName(newName) { showEditNameDialog = false }
            }
        )
    }
}

@Composable
private fun PlayLobbyTab(
    currentUserId: String,
    profile: PlayerProfile?,
    myActiveGames: List<ChessGame>,
    openTablesState: UiState<List<ChessGame>>,
    openTables: List<ChessGame>,
    isBusy: Boolean,
    onCreateTableClick: () -> Unit,
    onJoinCodeClick: () -> Unit,
    onPassAndPlayClick: () -> Unit,
    onJoinPublicTable: (String) -> Unit,
    onResumeGame: (String) -> Unit
) {
    val previewHero = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_chess_1798622594110)
    } else null

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Editorial Masthead
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "GAMBIT CLUB",
                        style = MaterialTheme.typography.labelMedium,
                        color = AntiqueBrass
                    )
                    Text(
                        text = profile?.displayName ?: "Grand Salon",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AntiqueBrass.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChessPieceIcon(
                            piece = ChessPiece(PieceColor.WHITE, PieceType.KNIGHT),
                            size = 18.dp
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${profile?.rating ?: 1200}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Hero Banner with real Staunton photography
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
            ) {
                AsyncImage(
                    model = R.drawable.img_hero_chess_1798622594110,
                    contentDescription = "Carved wooden Staunton king and knight",
                    placeholder = previewHero,
                    error = previewHero,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0.0f to EspressoVoid.copy(alpha = 0.94f),
                                    0.52f to EspressoVoid.copy(alpha = 0.68f),
                                    1.0f to Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth(0.68f)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Challenge\na Friend",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Create a live table with clocks and share a 6-character code.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onCreateTableClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("hero_create_table_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Table", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Secondary Actions Row: Join by Code + Pass & Play
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    onClick = onJoinCodeClick,
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("join_by_code_card")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Login,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Join Code",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Enter 6 letters",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Surface(
                    onClick = onPassAndPlayClick,
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pass_and_play_card")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.People,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Pass & Play",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Same device",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Active games resume strip
        if (myActiveGames.isNotEmpty()) {
            item {
                SectionHeader("YOUR ACTIVE TABLES", "${myActiveGames.size} live")
            }
            items(myActiveGames.take(3), key = { "active_${it.roomCode}" }) { game ->
                ActiveGameBannerCard(
                    game = game,
                    currentUserId = currentUserId,
                    onClick = { onResumeGame(game.roomCode) }
                )
            }
        }

        // Open public lobby
        item {
            SectionHeader("OPEN PUBLIC TABLES", if (openTables.isEmpty()) "0 open" else "${openTables.size} waiting")
        }

        when (openTablesState) {
            is UiState.Loading -> item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            is UiState.Error -> item {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = openTablesState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            is UiState.Success -> {
                if (openTables.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                ChessPieceIcon(
                                    piece = ChessPiece(PieceColor.BLACK, PieceType.PAWN),
                                    size = 44.dp
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "No open seats right now",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Start a public table so others can sit across from you, or play Pass & Play.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(openTables, key = { "open_${it.roomCode}" }) { table ->
                        OpenTableCard(
                            game = table,
                            isBusy = isBusy,
                            onJoin = { onJoinPublicTable(table.roomCode) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchesTab(
    currentUserId: String,
    myGamesState: UiState<List<ChessGame>>,
    myGames: List<ChessGame>,
    onOpenGame: (String) -> Unit,
    onCancelWaiting: (String) -> Unit,
    onCreateTableClick: () -> Unit
) {
    val active = remember(myGames) { myGames.filter { !it.isTerminal() } }
    val finished = remember(myGames) { myGames.filter { it.isTerminal() } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Matches",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Resume live games or review your completed matches.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        when (myGamesState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> item {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = myGamesState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            is UiState.Success -> {
                if (myGames.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                ChessPieceIcon(ChessPiece(PieceColor.WHITE, PieceType.QUEEN), size = 48.dp)
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "Your matchbook is blank",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Create your first table to begin building a game record.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(16.dp))
                                FilledTonalButton(
                                    onClick = onCreateTableClick,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Create Table")
                                }
                            }
                        }
                    }
                } else {
                    if (active.isNotEmpty()) {
                        item { SectionHeader("ACTIVE & WAITING", "${active.size}") }
                        items(active, key = { "my_active_${it.roomCode}" }) { game ->
                            MatchRowCard(
                                game = game,
                                currentUserId = currentUserId,
                                onClick = { onOpenGame(game.roomCode) },
                                onCancel = if (game.parsedStatus() == GameStatus.WAITING && game.creatorId == currentUserId) {
                                    { onCancelWaiting(game.roomCode) }
                                } else null
                            )
                        }
                    }
                    if (finished.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(6.dp))
                            SectionHeader("COMPLETED", "${finished.size}")
                        }
                        items(finished, key = { "my_done_${it.roomCode}" }) { game ->
                            MatchRowCard(
                                game = game,
                                currentUserId = currentUserId,
                                onClick = { onOpenGame(game.roomCode) },
                                onCancel = null
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClubProfileTab(
    profile: PlayerProfile?,
    myGames: List<ChessGame>,
    onEditName: () -> Unit,
    onSignOut: () -> Unit
) {
    val wins = profile?.wins ?: 0L
    val losses = profile?.losses ?: 0L
    val draws = profile?.draws ?: 0L
    val total = (wins + losses + draws).coerceAtLeast(1L)
    val winRate = if (wins + losses + draws == 0L) 0 else ((wins * 100L) / total).toInt()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Club Card",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, AntiqueBrass.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(22.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .border(1.5.dp, AntiqueBrass, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            ChessPieceIcon(ChessPiece(PieceColor.WHITE, PieceType.KING), size = 38.dp)
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile?.displayName ?: "Club Player",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Rating ${profile?.rating ?: 1200} · ${myGames.size} tables",
                                style = MaterialTheme.typography.labelMedium,
                                color = AntiqueBrass
                            )
                        }
                        IconButton(
                            onClick = onEditName,
                            modifier = Modifier.testTag("edit_name_button")
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Edit display name",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(Modifier.height(22.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatColumn("WINS", wins.toString(), BaizeEmerald)
                        StatColumn("DRAWS", draws.toString(), MaterialTheme.colorScheme.onSurfaceVariant)
                        StatColumn("LOSSES", losses.toString(), MaterialTheme.colorScheme.tertiary)
                    }

                    Spacer(Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Win rate", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$winRate%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (winRate / 100f).coerceIn(0f, 1f) },
                        color = BaizeEmerald,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Sign Out",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.headlineMedium, color = color)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SectionHeader(title: String, trailing: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = trailing,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ActiveGameBannerCard(
    game: ChessGame,
    currentUserId: String,
    onClick: () -> Unit
) {
    val waiting = game.parsedStatus() == GameStatus.WAITING
    val myTurn = game.isPlayersTurn(currentUserId)
    val badgeColor = when {
        waiting -> MaterialTheme.colorScheme.primary
        myTurn -> BaizeEmerald
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val badgeText = when {
        waiting -> "WAITING · ${game.roomCode}"
        myTurn -> "YOUR MOVE"
        else -> "OPPONENT TURN"
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            if (myTurn) 1.5.dp else 1.dp,
            if (myTurn) BaizeEmerald.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_game_${game.roomCode}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChessPieceIcon(
                piece = ChessPiece(
                    if (game.playerIsWhite(currentUserId)) PieceColor.WHITE else PieceColor.BLACK,
                    PieceType.KNIGHT
                ),
                size = 38.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (waiting) "Waiting for opponent" else "vs ${game.opponentNameFor(currentUserId)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${game.timeControlLabel()} · Move ${game.moveCount / 2 + 1}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                color = badgeColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun OpenTableCard(
    game: ChessGame,
    isBusy: Boolean,
    onJoin: () -> Unit
) {
    val hostIsWhite = game.whiteId.isNotBlank()
    val hostName = if (hostIsWhite) game.whiteName else game.blackName
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Show the color YOU will play (opposite of host)
            ChessPieceIcon(
                piece = ChessPiece(if (hostIsWhite) PieceColor.BLACK else PieceColor.WHITE, PieceType.ROOK),
                size = 38.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Public,
                        contentDescription = null,
                        tint = BaizeEmerald,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = hostName.ifBlank { "Club Player" },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${game.timeControlLabel()} · Play ${if (hostIsWhite) "Black" else "White"} · ${game.roomCode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Button(
                onClick = onJoin,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("join_table_${game.roomCode}")
            ) {
                Text("Join", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun MatchRowCard(
    game: ChessGame,
    currentUserId: String,
    onClick: () -> Unit,
    onCancel: (() -> Unit)?
) {
    val status = game.parsedStatus()
    val resultLabel = when {
        status == GameStatus.WAITING -> "Waiting"
        status == GameStatus.ACTIVE -> if (game.isPlayersTurn(currentUserId)) "Your turn" else "Active"
        game.winnerId == "DRAW" -> "Draw"
        game.winnerId == currentUserId -> "Victory"
        else -> "Defeat"
    }
    val resultColor = when (resultLabel) {
        "Victory", "Your turn" -> BaizeEmerald
        "Defeat" -> MaterialTheme.colorScheme.tertiary
        "Waiting" -> AntiqueBrass
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("match_row_${game.roomCode}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChessPieceIcon(
                piece = ChessPiece(
                    if (game.playerIsWhite(currentUserId)) PieceColor.WHITE else PieceColor.BLACK,
                    PieceType.BISHOP
                ),
                size = 34.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (status == GameStatus.WAITING) "Open Table · ${game.roomCode}" else "vs ${game.opponentNameFor(currentUserId)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${game.timeControlLabel()} · ${game.movesSan.size} plies · ${game.roomCode}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = resultLabel,
                style = MaterialTheme.typography.labelMedium,
                color = resultColor,
                modifier = Modifier.padding(end = if (onCancel != null) 4.dp else 0.dp)
            )
            if (onCancel != null) {
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("cancel_table_${game.roomCode}")
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Cancel waiting room",
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }
    }
}

@Composable
private fun JoinByCodeDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onJoin: (String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text("Join Table by Code", style = MaterialTheme.typography.headlineMedium)
        },
        text = {
            Column {
                Text(
                    text = "Ask your opponent for their 6-character table code.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = { raw ->
                        code = raw.uppercase().filter { it.isLetterOrDigit() }.take(6)
                    },
                    label = { Text("Room Code") },
                    placeholder = { Text("K7M2P9") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleLarge,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Go
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = { if (code.length == 6 && !isBusy) onJoin(code) }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("room_code_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onJoin(code) },
                enabled = code.length == 6 && !isBusy,
                modifier = Modifier.testTag("confirm_join_code_button")
            ) {
                Text(if (isBusy) "Joining..." else "Join Table")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun EditDisplayNameDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Display Name", style = MaterialTheme.typography.headlineMedium) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(40) },
                label = { Text("Player Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("display_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(text) },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("save_name_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
