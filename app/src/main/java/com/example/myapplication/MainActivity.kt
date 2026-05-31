package com.example.myapplication

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextField
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.myapplication.bluetooth.BluetoothConnectionState
import com.example.myapplication.bluetooth.BluetoothGameManager
import com.example.myapplication.bluetooth.BluetoothMessage
import com.example.myapplication.bluetooth.BluetoothService
import com.example.myapplication.game.ChessGame
import com.example.myapplication.model.*

enum class AppScreen {
    HOME,
    LOCAL_GAME,
    BLUETOOTH_SETUP,
    BLUETOOTH_GAME
}

enum class BluetoothMode {
    NONE,
    HOST,
    JOIN
}

enum class BluetoothSetupAction {
    START_HOST,
    SHOW_DEVICE_SELECTION,
    CONNECT_TO_DEVICE
}

enum class MultiplayerUiState {
    SETUP,
    HOSTING,
    DEVICE_SELECTION,
    CONNECTING,
    CONNECTED,
    IN_GAME,
    DISCONNECTED
}

class MainActivity : ComponentActivity() {
    private val game = ChessGame()
    private val bluetoothGame = ChessGame()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            ChessApp()
        }
    }

    @Composable
    fun ChessApp() {
        var currentScreen by remember { mutableStateOf(AppScreen.HOME) }
        var selectedBluetoothMode by remember { mutableStateOf(BluetoothMode.NONE) }
        val bluetoothAdapter = remember { getBluetoothAdapter() }
        val bluetoothService = remember(bluetoothAdapter) {
            bluetoothAdapter?.let { BluetoothService(it) }
        }
        val bluetoothGameManager = remember(bluetoothService) {
            bluetoothService?.let {
                BluetoothGameManager(
                    chessGame = bluetoothGame,
                    bluetoothService = it
                )
            }
        }

        when (currentScreen) {
            AppScreen.HOME -> HomeScreen(
                onPlayLocal = { currentScreen = AppScreen.LOCAL_GAME },
                onPlayBluetooth = { currentScreen = AppScreen.BLUETOOTH_SETUP }
            )

            AppScreen.LOCAL_GAME -> ChessBoard(game)

            AppScreen.BLUETOOTH_SETUP -> BluetoothSetupScreen(
                bluetoothAdapter = bluetoothAdapter,
                bluetoothService = bluetoothService,
                onModeSelected = { selectedBluetoothMode = it },
                onBack = { currentScreen = AppScreen.HOME },
                onOpenBluetoothGame = { currentScreen = AppScreen.BLUETOOTH_GAME }
            )

            AppScreen.BLUETOOTH_GAME -> BluetoothChessScreen(
                game = bluetoothGame,
                bluetoothGameManager = bluetoothGameManager,
                bluetoothService = bluetoothService,
                bluetoothMode = selectedBluetoothMode,
                onBack = { currentScreen = AppScreen.BLUETOOTH_SETUP }
            )
        }
    }

    @Composable
    fun HomeScreen(
        onPlayLocal: () -> Unit,
        onPlayBluetooth: () -> Unit
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Chess",
                fontSize = 32.sp,
                modifier = Modifier.padding(bottom = 24.dp)
            )

            Button(
                onClick = onPlayLocal,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Text("Play on Same Device")
            }

            Button(
                onClick = onPlayBluetooth,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Play via Bluetooth")
            }
        }
    }

    @Composable
    fun BluetoothSetupScreen(
        bluetoothAdapter: BluetoothAdapter?,
        bluetoothService: BluetoothService?,
        onModeSelected: (BluetoothMode) -> Unit,
        onBack: () -> Unit,
        onOpenBluetoothGame: () -> Unit
    ) {
        var mode by remember { mutableStateOf(BluetoothMode.NONE) }
        var uiState by remember { mutableStateOf(MultiplayerUiState.SETUP) }
        var statusText by remember { mutableStateOf("Choose how you want to connect") }
        var pairedDevices by remember { mutableStateOf(emptyList<BluetoothDevice>()) }
        var selectedDevice by remember { mutableStateOf<BluetoothDevice?>(null) }
        var pendingAction by remember { mutableStateOf<BluetoothSetupAction?>(null) }

        DisposableEffect(bluetoothService) {
            if (bluetoothService != null) {
                bluetoothService.setOnConnectionStateChanged { state ->
                    runOnUiThread {
                        when (state) {
                            BluetoothConnectionState.Listening -> {
                                uiState = MultiplayerUiState.HOSTING
                                statusText = "Waiting for opponent..."
                            }
                            BluetoothConnectionState.Connecting -> {
                                uiState = MultiplayerUiState.CONNECTING
                                statusText = "Connecting..."
                            }
                            BluetoothConnectionState.Connected -> {
                                uiState = MultiplayerUiState.CONNECTED
                                statusText = "Connected"
                                onOpenBluetoothGame()
                            }
                            is BluetoothConnectionState.Error -> {
                                uiState = if (state.message.contains("Disconnected", ignoreCase = true)) {
                                    MultiplayerUiState.DISCONNECTED
                                } else {
                                    MultiplayerUiState.SETUP
                                }
                                statusText = friendlyBluetoothError(state.message)
                            }
                            BluetoothConnectionState.Idle -> {
                                if (uiState != MultiplayerUiState.DISCONNECTED) {
                                    statusText = "Choose how you want to connect"
                                }
                            }
                        }
                    }
                }
            }

            onDispose {
            }
        }

        fun runPendingActionIfReady() {
            val action = pendingAction ?: return
            pendingAction = null

            when (action) {
                BluetoothSetupAction.START_HOST -> {
                    uiState = MultiplayerUiState.HOSTING
                    statusText = "Waiting for opponent..."
                    bluetoothService?.startHosting()
                }

                BluetoothSetupAction.SHOW_DEVICE_SELECTION -> {
                    pairedDevices = getBondedDevices(bluetoothAdapter)
                    uiState = MultiplayerUiState.DEVICE_SELECTION
                    statusText = if (pairedDevices.isEmpty()) {
                        statusText = "No paired Bluetooth devices found"
                        "No paired Bluetooth devices found"
                    } else {
                        "Select a paired device"
                    }
                }

                BluetoothSetupAction.CONNECT_TO_DEVICE -> {
                    val device = selectedDevice
                    if (device == null) {
                        uiState = MultiplayerUiState.DEVICE_SELECTION
                        statusText = "Select a paired device"
                        return
                    }

                    uiState = MultiplayerUiState.CONNECTING
                    statusText = "Connecting to ${device.displayName()}"
                    bluetoothService?.connectToDevice(device)
                }
            }
        }

        fun checkBluetoothEnabled(runPendingAction: Boolean = false) {
            if (bluetoothAdapter == null) {
                statusText = "Bluetooth not supported on this device"
                pendingAction = null
                return
            }

            if (isBluetoothEnabled(bluetoothAdapter)) {
                statusText = "Bluetooth enabled"
                if (runPendingAction) {
                    runPendingActionIfReady()
                }
            } else {
                statusText = "Bluetooth disabled"
            }
        }

        val enableBluetoothLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) {
            checkBluetoothEnabled(runPendingAction = true)
        }

        fun requestEnableBluetooth() {
            val enableBluetoothIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            enableBluetoothLauncher.launch(enableBluetoothIntent)
        }

        fun checkBluetoothEnabledOrRequest() {
            if (bluetoothAdapter == null) {
                statusText = "Bluetooth not supported on this device"
                pendingAction = null
                return
            }

            if (isBluetoothEnabled(bluetoothAdapter)) {
                statusText = "Bluetooth enabled"
                runPendingActionIfReady()
            } else {
                statusText = "Bluetooth disabled"
                requestEnableBluetooth()
            }
        }

        val permissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            if (permissions.values.all { it }) {
                checkBluetoothEnabledOrRequest()
            } else {
                statusText = "Permissions denied"
                pendingAction = null
            }
        }

        fun startBluetoothReadinessCheck(
            selectedMode: BluetoothMode,
            action: BluetoothSetupAction
        ) {
            mode = selectedMode
            onModeSelected(selectedMode)
            pendingAction = action
            statusText = "Checking permissions..."

            if (bluetoothAdapter == null) {
                statusText = "Bluetooth not supported on this device"
                pendingAction = null
                return
            }

            if (hasBluetoothRuntimePermissions()) {
                checkBluetoothEnabledOrRequest()
            } else {
                permissionLauncher.launch(requiredBluetoothRuntimePermissions())
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Bluetooth Multiplayer",
                fontSize = 28.sp,
                modifier = Modifier.padding(bottom = 24.dp)
            )

            Text(
                text = statusText,
                modifier = Modifier.padding(bottom = 24.dp)
            )

            when (uiState) {
                MultiplayerUiState.SETUP,
                MultiplayerUiState.DISCONNECTED -> {
                    Button(
                        onClick = {
                            startBluetoothReadinessCheck(
                                selectedMode = BluetoothMode.HOST,
                                action = BluetoothSetupAction.START_HOST
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Host Game")
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            startBluetoothReadinessCheck(
                                selectedMode = BluetoothMode.JOIN,
                                action = BluetoothSetupAction.SHOW_DEVICE_SELECTION
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Join Game")
                    }
                }

                MultiplayerUiState.HOSTING -> {
                    Text(
                        text = "Waiting for opponent...",
                        fontSize = 20.sp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    Text("Ask the other player to join from their paired devices.")
                }

                MultiplayerUiState.DEVICE_SELECTION -> {
                    if (pairedDevices.isEmpty()) {
                        Text("Pair devices in Android Bluetooth settings, then return here.")
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                        ) {
                            items(pairedDevices) { device ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedDevice = device
                                            startBluetoothReadinessCheck(
                                                selectedMode = BluetoothMode.JOIN,
                                                action = BluetoothSetupAction.CONNECT_TO_DEVICE
                                            )
                                        }
                                        .padding(vertical = 12.dp)
                                ) {
                                    Text(
                                        text = device.displayName(),
                                        fontSize = 18.sp
                                    )
                                    Text(
                                        text = device.address,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }

                MultiplayerUiState.CONNECTING -> {
                    Text("Connecting...")
                }

                MultiplayerUiState.CONNECTED,
                MultiplayerUiState.IN_GAME -> {
                    Text("Connected")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (uiState == MultiplayerUiState.DEVICE_SELECTION) {
                Button(
                    onClick = {
                        pairedDevices = getBondedDevices(bluetoothAdapter)
                        statusText = if (pairedDevices.isEmpty()) {
                            "No paired Bluetooth devices found"
                        } else {
                            "Select a paired device"
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Text("Refresh Paired Devices")
                }
            }

            Button(
                onClick = {
                    bluetoothService?.disconnect()
                    uiState = MultiplayerUiState.SETUP
                    statusText = "Choose how you want to connect"
                    onBack()
                }
            ) {
                Text("Back")
            }
        }
    }

    @Composable
    fun BluetoothChessScreen(
        game: ChessGame,
        bluetoothGameManager: BluetoothGameManager?,
        bluetoothService: BluetoothService?,
        bluetoothMode: BluetoothMode,
        onBack: () -> Unit
    ) {
        var remoteMoveVersion by remember { mutableIntStateOf(0) }
        var bluetoothGameStatus by remember { mutableStateOf("Bluetooth move sync ready") }
        var localPlayerColor by remember { mutableStateOf(bluetoothGameManager?.localPlayerColor) }
        var isMultiplayerReady by remember {
            mutableStateOf(bluetoothGameManager?.isMultiplayerReady == true)
        }
        var isConnectionLost by remember { mutableStateOf(false) }
        var hasIncomingRematchRequest by remember {
            mutableStateOf(bluetoothGameManager?.hasIncomingRematchRequest == true)
        }
        var gameOverVersion by remember { mutableIntStateOf(0) }
        var customMinutes by remember { mutableStateOf("5") }
        var customIncrement by remember { mutableStateOf("0") }

        DisposableEffect(bluetoothGameManager) {
            bluetoothService?.setOnConnectionStateChanged { state ->
                runOnUiThread {
                    when (state) {
                        BluetoothConnectionState.Connected -> {
                            isConnectionLost = false
                        }
                        is BluetoothConnectionState.Error -> {
                            if (state.message.contains("Disconnected", ignoreCase = true)) {
                                isConnectionLost = true
                                game.endGame()
                                gameOverVersion++
                                remoteMoveVersion++
                                bluetoothGameStatus = "Opponent disconnected"
                            } else {
                                bluetoothGameStatus = state.toStatusText()
                            }
                        }
                        else -> {
                            bluetoothGameStatus = state.toStatusText()
                        }
                    }
                }
            }

            if (bluetoothGameManager != null) {
                bluetoothGameManager.setOnGameSetupReceived {
                    runOnUiThread {
                        localPlayerColor = bluetoothGameManager.localPlayerColor
                        isMultiplayerReady = bluetoothGameManager.isMultiplayerReady
                        remoteMoveVersion++
                        bluetoothGameStatus = "Game setup received"
                    }
                }
                bluetoothGameManager.setOnGameEnded { message ->
                    runOnUiThread {
                        gameOverVersion++
                        remoteMoveVersion++
                        bluetoothGameStatus = message
                    }
                }
                bluetoothGameManager.setOnRematchRequested {
                    runOnUiThread {
                        hasIncomingRematchRequest = true
                        bluetoothGameStatus = "Opponent requested rematch"
                    }
                }
                bluetoothGameManager.setOnRematchReset {
                    runOnUiThread {
                        hasIncomingRematchRequest = false
                        gameOverVersion++
                        remoteMoveVersion++
                        bluetoothGameStatus = "Rematch started"
                    }
                }
                bluetoothGameManager.setOnRemoteMoveApplied {
                    runOnUiThread {
                        localPlayerColor = bluetoothGameManager.localPlayerColor
                        isMultiplayerReady = bluetoothGameManager.isMultiplayerReady
                        remoteMoveVersion++
                        bluetoothGameStatus = "Remote move applied"
                    }
                }
                bluetoothGameManager.setOnClockSyncApplied {
                    runOnUiThread {
                        remoteMoveVersion++
                        val flagged = game.clock.isFlagged()
                        bluetoothGameStatus = if (flagged != null) {
                            "$flagged flagged on time"
                        } else {
                            "Clock synchronized"
                        }
                    }
                }
                bluetoothGameManager.setOnInvalidRemoteMove {
                    runOnUiThread {
                        bluetoothGameStatus = "Received invalid remote move"
                    }
                }
                bluetoothGameManager.setOnNonMoveMessage { message ->
                    runOnUiThread {
                        bluetoothGameStatus = "Ignored ${message.toDisplayText()}"
                    }
                }
                bluetoothGameManager.startListening()
            } else {
                bluetoothGameStatus = "Bluetooth not available"
            }

            onDispose {
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            val turnText = if (isMultiplayerReady && localPlayerColor != null) {
                when {
                    isConnectionLost -> "Disconnected"
                    game.isGameOver -> "Game over"
                    game.currentTurn == localPlayerColor -> "Your turn"
                    else -> "Opponent's turn"
                }
            } else {
                "Waiting for game setup..."
            }
            val activeClockText = readActiveClockColor(game)?.let { "Active: $it" }
                ?: "Active: not started"
            val playerText = when (localPlayerColor) {
                PieceColor.WHITE -> "You are White"
                PieceColor.BLACK -> "You are Black"
                null -> "Color not assigned"
            }
            val opponentClockText = when (localPlayerColor) {
                PieceColor.WHITE -> "Opponent: ${formatTime(readBlackTime(game))}"
                PieceColor.BLACK -> "Opponent: ${formatTime(readWhiteTime(game))}"
                null -> "Opponent: --"
            }
            val yourClockText = when (localPlayerColor) {
                PieceColor.WHITE -> "You: ${formatTime(readWhiteTime(game))}"
                PieceColor.BLACK -> "You: ${formatTime(readBlackTime(game))}"
                null -> "You: --"
            }

            Text(
                text = "$opponentClockText - $bluetoothGameStatus",
                modifier = Modifier.padding(8.dp)
            )

            Text(
                text = "$yourClockText - $playerText - $turnText - $activeClockText",
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )

            if (!isMultiplayerReady) {
                when (bluetoothMode) {
                    BluetoothMode.HOST -> HostGameSetupControls(
                        customMinutes = customMinutes,
                        customIncrement = customIncrement,
                        onMinutesChanged = { customMinutes = it },
                        onIncrementChanged = { customIncrement = it },
                        onStartGame = { initialSeconds, incrementSeconds ->
                            val color = bluetoothGameManager?.configureHostGame(
                                initialSeconds = initialSeconds,
                                incrementSeconds = incrementSeconds
                            )
                            localPlayerColor = color
                            isMultiplayerReady = bluetoothGameManager?.isMultiplayerReady == true
                            remoteMoveVersion++
                            bluetoothGameStatus = "Game setup sent"
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(16.dp)
                    )

                    BluetoothMode.JOIN -> Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Waiting for game setup...")
                    }

                    BluetoothMode.NONE -> Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Choose Host or Join first")
                    }
                }
            } else {
                ChessBoard(
                    game = game,
                    boardVersion = remoteMoveVersion + gameOverVersion,
                    boardOrientation = localPlayerColor ?: PieceColor.WHITE,
                    moveHandler = { move ->
                        val moveSucceeded = bluetoothGameManager?.onLocalMove(move) ?: false
                        if (moveSucceeded) {
                            remoteMoveVersion++
                            bluetoothGameStatus = "Local move sent"
                        } else {
                            bluetoothGameStatus = "Move not allowed"
                        }
                        moveSucceeded
                    },
                    promotionMoveHandler = { move, promotionType ->
                        val moveSucceeded = bluetoothGameManager?.onLocalMove(
                            move = move,
                            promotionType = promotionType
                        ) ?: false
                        if (moveSucceeded) {
                            remoteMoveVersion++
                            bluetoothGameStatus = "Local promotion sent"
                        } else {
                            bluetoothGameStatus = "Promotion move not allowed"
                        }
                        moveSucceeded
                    },
                    enableClockDialog = false,
                    showClockLabels = false,
                    boardInteractionEnabled =
                        !isConnectionLost &&
                            !game.isGameOver &&
                            game.currentTurn == localPlayerColor,
                    onFlagged = { flagged ->
                        gameOverVersion++
                        bluetoothGameStatus = "$flagged flagged on time"
                        bluetoothGameManager?.sendClockSync()
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            if (isMultiplayerReady && !game.isGameOver && !isConnectionLost) {
                Button(
                    onClick = {
                        bluetoothGameManager?.resign()
                        gameOverVersion++
                        remoteMoveVersion++
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("Resign")
                }
            }

            if (game.isGameOver && !isConnectionLost) {
                Button(
                    onClick = {
                        val sent = bluetoothGameManager?.requestRematch() == true
                        bluetoothGameStatus = if (sent) {
                            "Rematch requested"
                        } else {
                            "Rematch unavailable"
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("Request Rematch")
                }
            }

            if (hasIncomingRematchRequest && !isConnectionLost) {
                Button(
                    onClick = {
                        val accepted = bluetoothGameManager?.acceptRematch() == true
                        if (accepted) {
                            hasIncomingRematchRequest = false
                            gameOverVersion++
                            remoteMoveVersion++
                            bluetoothGameStatus = "Rematch started"
                        } else {
                            bluetoothGameStatus = "Rematch unavailable"
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("Accept Rematch")
                }
            }

            Button(
                onClick = onBack,
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                Text("Back")
            }
        }
    }

    @Composable
    fun HostGameSetupControls(
        customMinutes: String,
        customIncrement: String,
        onMinutesChanged: (String) -> Unit,
        onIncrementChanged: (String) -> Unit,
        onStartGame: (initialSeconds: Int, incrementSeconds: Int) -> Unit,
        modifier: Modifier = Modifier
    ) {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Button(
                onClick = { onStartGame(60, 0) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Start Bullet (1+0)")
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = { onStartGame(180, 2) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Start Blitz (3+2)")
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = { onStartGame(600, 5) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Start Rapid (10+5)")
            }

            Spacer(modifier = Modifier.height(16.dp))

            TextField(
                value = customMinutes,
                onValueChange = onMinutesChanged,
                label = { Text("Minutes") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            TextField(
                value = customIncrement,
                onValueChange = onIncrementChanged,
                label = { Text("Increment (sec)") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    val minutes = customMinutes.toIntOrNull() ?: 5
                    val increment = customIncrement.toIntOrNull() ?: 0
                    onStartGame(minutes * 60, increment)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Start Custom Game")
            }
        }
    }

    @Composable
    fun ChessBoard(
        game: ChessGame,
        boardVersion: Int = 0,
        moveHandler: ((Move) -> Boolean)? = null,
        promotionMoveHandler: ((Move, PieceType) -> Boolean)? = null,
        enableClockDialog: Boolean = true,
        showClockLabels: Boolean = true,
        boardInteractionEnabled: Boolean = true,
        boardOrientation: PieceColor = PieceColor.WHITE,
        onFlagged: (PieceColor) -> Unit = {},
        modifier: Modifier = Modifier.fillMaxSize()
    ) {
        var showClockDialog by remember {
            mutableStateOf(enableClockDialog)
        }
        var customMinutes by remember {
            mutableStateOf("5")
        }

        var customIncrement by remember {
            mutableStateOf("0")
        }
        val isBlackOrientation = boardOrientation == PieceColor.BLACK
        var whiteTime by remember { mutableIntStateOf(readWhiteTime(game)) }
        var blackTime by remember { mutableIntStateOf(readBlackTime(game)) }
        LaunchedEffect(boardVersion) {
            whiteTime = readWhiteTime(game)
            blackTime = readBlackTime(game)
        }
        LaunchedEffect(showClockDialog) {
            if (showClockDialog) return@LaunchedEffect
            while (true) {
                kotlinx.coroutines.delay(1000)

                if (game.isGameOver) {
                    continue
                }

                game.clock.tick()

                whiteTime = game.clock.whiteTime
                blackTime = game.clock.blackTime

                val flagged = game.clock.isFlagged()
                if (flagged != null) {
                    game.endGame()
                    onFlagged(flagged)
                    println("$flagged flagged on time.")
                    break
                }
            }
        }
        var showPromotionDialog by remember {
    mutableStateOf(false)
}

var pendingPromotionMove by remember {
    mutableStateOf<Move?>(null)
}
        var selectedPosition by remember {
    mutableStateOf<Position?>(null)
}

val legalMoves = selectedPosition?.let {
    game.getLegalMoves(it)
} ?: emptyList()
        if (showClockDialog) {
            AlertDialog(
                onDismissRequest = {},
                title = { Text("Choose Time Control") },
                text = {
                    Column {

                        Text(
                            "Bullet (1+0)",
                            modifier = Modifier
                                .clickable {
                                    game.startClock(60, 0)
                                    whiteTime = game.clock.whiteTime
                                    blackTime = game.clock.blackTime
                                    showClockDialog = false
                                }
                                .padding(8.dp)
                        )

                        Text(
                            "Blitz (3+2)",
                            modifier = Modifier
                                .clickable {
                                    game.startClock(180, 2)
                                    whiteTime = game.clock.whiteTime
                                    blackTime = game.clock.blackTime
                                    showClockDialog = false
                                }
                                .padding(8.dp)
                        )

                        Text(
                            "Rapid (10+5)",
                            modifier = Modifier
                                .clickable {
                                    game.startClock(600, 5)
                                    whiteTime = game.clock.whiteTime
                                    blackTime = game.clock.blackTime
                                    showClockDialog = false
                                }
                                .padding(8.dp)
                        )

                        Text(
                            text = "Custom",
                            fontSize = 18.sp,
                            modifier = Modifier.padding(top = 12.dp)
                        )

                        TextField(
                            value = customMinutes,
                            onValueChange = { customMinutes = it },
                            label = { Text("Minutes") }
                        )

                        TextField(
                            value = customIncrement,
                            onValueChange = { customIncrement = it },
                            label = { Text("Increment (sec)") }
                        )

                        Button(
                            onClick = {

                                val minutes = customMinutes.toIntOrNull() ?: 5
                                val increment = customIncrement.toIntOrNull() ?: 0

                                game.startClock(
                                    initialSeconds = minutes * 60,
                                    incrementSeconds = increment
                                )

                                whiteTime = game.clock.whiteTime
                                blackTime = game.clock.blackTime

                                showClockDialog = false
                            },
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            Text("Start Custom Game")
                        }
                    }
                },
                confirmButton = {}
            )
        }
if (showPromotionDialog) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Choose Promotion") },
        text = {
            Column {
                listOf(
                    PieceType.QUEEN,
                    PieceType.ROOK,
                    PieceType.BISHOP,
                    PieceType.KNIGHT
                ).forEach { type ->

                    Text(
                        text = type.name,
                        modifier = Modifier
                            .clickable {
                                val promotionMove = pendingPromotionMove
                                if (promotionMove != null) {
                                    val moveSucceeded = promotionMoveHandler?.invoke(
                                        promotionMove,
                                        type
                                    ) ?: run {
                                        val localMoveSucceeded = game.makeMove(promotionMove)
                                        if (localMoveSucceeded) {
                                            game.promotePawn(
                                                promotionMove.to,
                                                type
                                            )
                                        }
                                        localMoveSucceeded
                                    }

                                    if (moveSucceeded) {
                                        whiteTime = readWhiteTime(game)
                                        blackTime = readBlackTime(game)
                                    }
                                }

                                showPromotionDialog = false
                                pendingPromotionMove = null
                            }
                            .padding(8.dp)
                    )
                }
            }
        },
        confirmButton = {}
    )
}
        Column(
            modifier = modifier
        ) {

            if (showClockLabels) {
                Text(
                    text = "Black: ${formatTime(blackTime)}",
                    fontSize = 24.sp,
                    modifier = Modifier.padding(8.dp)
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(8),
                modifier = Modifier.weight(1f)
            ) {
                items(64) { index ->

                    val row = index / 8
                    val col = index % 8
                    val boardRow = if (isBlackOrientation) 7 - row else row
                    val boardCol = if (isBlackOrientation) 7 - col else col
                    val boardPosition = Position(boardRow, boardCol)

                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .background(
                                when {
                                    legalMoves.any { it.to == boardPosition } ->
                                        Color.Yellow

                                    (row + col) % 2 == 0 ->
                                        Color(0xFFEEEED2)

                                    else ->
                                        Color(0xFF769656)
                                }
                            )
                            .clickable(enabled = !showClockDialog && boardInteractionEnabled) {

                                val clickedPos = boardPosition

                                if (selectedPosition == null) {
                                    selectedPosition = clickedPos
                                } else {

                                    val move = Move(
                                        selectedPosition!!,
                                        clickedPos
                                    )

                                    if (game.requiresPromotion(move)) {
                                        pendingPromotionMove = move
                                        showPromotionDialog = true
                                    } else {
                                        val moveSucceeded = moveHandler?.invoke(move)
                                            ?: game.makeMove(move)

                                        if (moveSucceeded) {
                                            whiteTime = game.clock.whiteTime
                                            blackTime = game.clock.blackTime
                                        }
                                    }

                                    selectedPosition = null
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = pieceToUnicode(game.board.grid[boardRow][boardCol]),
                            fontSize = 28.sp
                        )
                    }
                }
            }

            if (showClockLabels) {
                Text(
                    text = "White: ${formatTime(whiteTime)}",
                    fontSize = 24.sp,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }
    }

    private fun pieceToUnicode(piece: Piece?): String {
        return when (piece?.type) {
            PieceType.KING -> if (piece.color == PieceColor.WHITE) "♔" else "♚"
            PieceType.QUEEN -> if (piece.color == PieceColor.WHITE) "♕" else "♛"
            PieceType.ROOK -> if (piece.color == PieceColor.WHITE) "♖" else "♜"
            PieceType.BISHOP -> if (piece.color == PieceColor.WHITE) "♗" else "♝"
            PieceType.KNIGHT -> if (piece.color == PieceColor.WHITE) "♘" else "♞"
            PieceType.PAWN -> if (piece.color == PieceColor.WHITE) "♙" else "♟"
            null -> ""
        }
    }
    private fun formatTime(seconds: Int): String {
        val mins = seconds / 60
        val secs = seconds % 60
        return "%d:%02d".format(mins, secs)
    }

    private fun readWhiteTime(game: ChessGame): Int {
        return try {
            game.clock.whiteTime
        } catch (_: UninitializedPropertyAccessException) {
            0
        }
    }

    private fun readBlackTime(game: ChessGame): Int {
        return try {
            game.clock.blackTime
        } catch (_: UninitializedPropertyAccessException) {
            0
        }
    }

    private fun readActiveClockColor(game: ChessGame): PieceColor? {
        return try {
            game.clock.activeColor
        } catch (_: UninitializedPropertyAccessException) {
            null
        }
    }

    private fun getBluetoothAdapter(): BluetoothAdapter? {
        val bluetoothManager = getSystemService(BluetoothManager::class.java)
        return bluetoothManager?.adapter
    }

    private fun hasBluetoothRuntimePermissions(): Boolean {
        return requiredBluetoothRuntimePermissions().all { permission ->
            ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requiredBluetoothRuntimePermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            emptyArray()
        }
    }

    private fun isBluetoothEnabled(bluetoothAdapter: BluetoothAdapter): Boolean {
        return try {
            bluetoothAdapter.isEnabled
        } catch (_: SecurityException) {
            false
        }
    }

    private fun getFirstBondedDevice(): BluetoothDevice? {
        return try {
            getBluetoothAdapter()?.bondedDevices?.firstOrNull()
        } catch (_: SecurityException) {
            null
        }
    }

    private fun getBondedDevices(bluetoothAdapter: BluetoothAdapter?): List<BluetoothDevice> {
        return try {
            bluetoothAdapter?.bondedDevices?.toList().orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    private fun BluetoothDevice.displayName(): String {
        return try {
            name ?: "Unnamed device"
        } catch (_: SecurityException) {
            "Paired device"
        }
    }

    private fun friendlyBluetoothError(message: String): String {
        return when {
            message.contains("Disconnected", ignoreCase = true) ->
                "Bluetooth disconnected"
            message.contains("Connection failed", ignoreCase = true) ->
                "Connection failed"
            message.contains("permission", ignoreCase = true) ->
                "Bluetooth permission is required"
            message.contains("decode", ignoreCase = true) ->
                "Received an unsupported Bluetooth message"
            message.contains("encode", ignoreCase = true) ->
                "Could not send Bluetooth message"
            else -> "Bluetooth connection error"
        }
    }

    private fun BluetoothConnectionState.toStatusText(): String {
        return when (this) {
            BluetoothConnectionState.Idle -> "Idle"
            BluetoothConnectionState.Listening -> "Listening..."
            BluetoothConnectionState.Connecting -> "Connecting..."
            BluetoothConnectionState.Connected -> "Connected"
            is BluetoothConnectionState.Error -> "Error: $message"
        }
    }

    private fun BluetoothMessage.toDisplayText(): String {
        return when (this) {
            is BluetoothMessage.ChatMessage -> "ChatMessage: $text"
            is BluetoothMessage.MovePlayed ->
                if (promotionType == null) {
                    "MovePlayed: ($fromRow, $fromCol) to ($toRow, $toCol)"
                } else {
                    "MovePlayed: ($fromRow, $fromCol) to ($toRow, $toCol), promote $promotionType"
                }
            is BluetoothMessage.GameSetup ->
                "GameSetup: ${initialSeconds}s + ${incrementSeconds}s"
            is BluetoothMessage.ClockSync ->
                "ClockSync: White ${whiteTime}s, Black ${blackTime}s, active $activeColor"
            BluetoothMessage.Resign -> "Resign"
            BluetoothMessage.RematchRequest -> "RematchRequest"
            BluetoothMessage.RematchAccepted -> "RematchAccepted"
        }
    }
}
