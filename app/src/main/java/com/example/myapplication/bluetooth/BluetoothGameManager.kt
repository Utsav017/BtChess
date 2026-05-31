package com.example.myapplication.bluetooth

import com.example.myapplication.game.ChessGame
import com.example.myapplication.model.Move
import com.example.myapplication.model.PieceColor
import com.example.myapplication.model.PieceType
import com.example.myapplication.model.Position
import kotlin.random.Random

class BluetoothGameManager(
    private val chessGame: ChessGame,
    private val bluetoothService: BluetoothService
) {
    var localPlayerColor: PieceColor? = null
        private set
    var isMultiplayerReady: Boolean = false
        private set
    var hasIncomingRematchRequest: Boolean = false
        private set

    private var onRemoteMoveApplied: () -> Unit = {}
    private var onInvalidRemoteMove: () -> Unit = {}
    private var onNonMoveMessage: (BluetoothMessage) -> Unit = {}
    private var onGameSetupReceived: () -> Unit = {}
    private var onClockSyncApplied: () -> Unit = {}
    private var onGameEnded: (String) -> Unit = {}
    private var onRematchRequested: () -> Unit = {}
    private var onRematchReset: () -> Unit = {}

    private var initialSeconds: Int? = null
    private var incrementSeconds: Int? = null

    fun setOnRemoteMoveApplied(listener: () -> Unit) {
        onRemoteMoveApplied = listener
    }

    fun setOnInvalidRemoteMove(listener: () -> Unit) {
        onInvalidRemoteMove = listener
    }

    fun setOnNonMoveMessage(listener: (BluetoothMessage) -> Unit) {
        onNonMoveMessage = listener
    }

    fun setOnGameSetupReceived(listener: () -> Unit) {
        onGameSetupReceived = listener
    }

    fun setOnClockSyncApplied(listener: () -> Unit) {
        onClockSyncApplied = listener
    }

    fun setOnGameEnded(listener: (String) -> Unit) {
        onGameEnded = listener
    }

    fun setOnRematchRequested(listener: () -> Unit) {
        onRematchRequested = listener
    }

    fun setOnRematchReset(listener: () -> Unit) {
        onRematchReset = listener
    }

    fun startListening() {
        bluetoothService.setOnMessageReceived { message ->
            when (message) {
                is BluetoothMessage.MovePlayed -> applyRemoteMove(message)
                is BluetoothMessage.GameSetup -> applyGameSetup(message)
                is BluetoothMessage.ClockSync -> applyClockSync(message)
                BluetoothMessage.Resign -> applyRemoteResign()
                BluetoothMessage.RematchRequest -> applyRematchRequest()
                BluetoothMessage.RematchAccepted -> applyRematchAccepted()
                else -> onNonMoveMessage(message)
            }
        }
    }

    fun configureHostGame(
        initialSeconds: Int,
        incrementSeconds: Int
    ): PieceColor {
        val hostIsWhite = Random.nextBoolean()
        val hostColor = if (hostIsWhite) PieceColor.WHITE else PieceColor.BLACK

        localPlayerColor = hostColor
        isMultiplayerReady = true
        this.initialSeconds = initialSeconds
        this.incrementSeconds = incrementSeconds
        chessGame.startClock(initialSeconds, incrementSeconds)

        bluetoothService.sendMessage(
            BluetoothMessage.GameSetup(
                initialSeconds = initialSeconds,
                incrementSeconds = incrementSeconds,
                localPlayerIsWhite = hostIsWhite
            )
        )

        return hostColor
    }

    fun resign() {
        if (chessGame.isGameOver) return

        chessGame.endGame()
        bluetoothService.sendMessage(BluetoothMessage.Resign)
        onGameEnded("You resigned")
    }

    fun requestRematch(): Boolean {
        if (!chessGame.isGameOver) {
            return false
        }

        bluetoothService.sendMessage(BluetoothMessage.RematchRequest)
        return true
    }

    fun acceptRematch(): Boolean {
        if (!hasIncomingRematchRequest) {
            return false
        }

        hasIncomingRematchRequest = false
        resetMultiplayerGame()
        bluetoothService.sendMessage(BluetoothMessage.RematchAccepted)
        return true
    }

    fun onLocalMove(
        move: Move,
        promotionType: PieceType? = null
    ): Boolean {
        if (!isMultiplayerReady) {
            return false
        }
        if (chessGame.isGameOver) {
            return false
        }

        val playerColor = localPlayerColor ?: return false
        if (chessGame.currentTurn != playerColor) {
            return false
        }

        val requiresPromotion = try {
            chessGame.requiresPromotion(move)
        } catch (_: RuntimeException) {
            false
        }
        if (requiresPromotion != (promotionType != null)) {
            return false
        }

        val moveSucceeded = try {
            chessGame.makeMove(move)
        } catch (_: IllegalStateException) {
            false
        } catch (_: UninitializedPropertyAccessException) {
            false
        }

        if (!moveSucceeded) {
            return false
        }

        if (promotionType != null && !applyPromotion(move, promotionType)) {
            return false
        }

        val clockSync = createClockSync() ?: return true
        bluetoothService.sendMessages(
            listOf(
                BluetoothMessage.MovePlayed(
                    fromRow = move.from.row,
                    fromCol = move.from.col,
                    toRow = move.to.row,
                    toCol = move.to.col,
                    promotionType = promotionType?.name
                ),
                clockSync
            )
        )

        return true
    }

    fun sendClockSync() {
        bluetoothService.sendMessage(createClockSync() ?: return)
    }

    private fun createClockSync(): BluetoothMessage.ClockSync? {
        val clock = try {
            chessGame.clock
        } catch (_: UninitializedPropertyAccessException) {
            return null
        }

        return BluetoothMessage.ClockSync(
            whiteTime = clock.whiteTime,
            blackTime = clock.blackTime,
            activeColor = clock.activeColor.name
        )
    }

    private fun applyRemoteMove(message: BluetoothMessage.MovePlayed) {
        if (!isMultiplayerReady) {
            onInvalidRemoteMove()
            return
        }
        if (chessGame.isGameOver) {
            return
        }

        val move = Move(
            from = Position(message.fromRow, message.fromCol),
            to = Position(message.toRow, message.toCol)
        )

        val promotionType = if (message.promotionType == null) {
            null
        } else {
            try {
                PieceType.valueOf(message.promotionType)
            } catch (_: IllegalArgumentException) {
                onInvalidRemoteMove()
                return
            }
        }

        val requiresPromotion = try {
            chessGame.requiresPromotion(move)
        } catch (_: RuntimeException) {
            false
        }
        if (requiresPromotion != (promotionType != null)) {
            onInvalidRemoteMove()
            return
        }

        val moveSucceeded = try {
            chessGame.makeMove(move)
        } catch (_: IllegalStateException) {
            false
        } catch (_: UninitializedPropertyAccessException) {
            false
        }

        if (moveSucceeded) {
            val promotionApplied = promotionType?.let {
                applyPromotion(move, it)
            } ?: true

            if (!promotionApplied) {
                onInvalidRemoteMove()
                return
            }

            onRemoteMoveApplied()
        } else {
            onInvalidRemoteMove()
        }
    }

    private fun applyPromotion(
        move: Move,
        promotionType: PieceType
    ): Boolean {
        val promotedPiece = chessGame.board.grid[move.to.row][move.to.col]
            ?: return false

        if (promotedPiece.type != PieceType.PAWN) {
            return false
        }

        if (
            (promotedPiece.color == PieceColor.WHITE && move.to.row != 0) ||
            (promotedPiece.color == PieceColor.BLACK && move.to.row != 7)
        ) {
            return false
        }

        chessGame.promotePawn(move.to, promotionType)
        return true
    }

    private fun applyGameSetup(message: BluetoothMessage.GameSetup) {
        localPlayerColor = if (message.localPlayerIsWhite) {
            PieceColor.BLACK
        } else {
            PieceColor.WHITE
        }
        isMultiplayerReady = true
        initialSeconds = message.initialSeconds
        incrementSeconds = message.incrementSeconds
        chessGame.startClock(
            initialSeconds = message.initialSeconds,
            incrementSeconds = message.incrementSeconds
        )
        onGameSetupReceived()
    }

    private fun applyClockSync(message: BluetoothMessage.ClockSync) {
        if (!isMultiplayerReady) {
            return
        }

        val activeColor = try {
            PieceColor.valueOf(message.activeColor)
        } catch (_: IllegalArgumentException) {
            return
        }

        try {
            chessGame.clock.synchronize(
                whiteTime = message.whiteTime,
                blackTime = message.blackTime,
                activeColor = activeColor
            )
            if (chessGame.clock.isFlagged() != null) {
                chessGame.endGame()
                onGameEnded("Game over on time")
            }
            onClockSyncApplied()
        } catch (_: UninitializedPropertyAccessException) {
        }
    }

    private fun applyRemoteResign() {
        chessGame.endGame()
        onGameEnded("Opponent resigned")
    }

    private fun applyRematchRequest() {
        if (!chessGame.isGameOver) {
            return
        }

        hasIncomingRematchRequest = true
        onRematchRequested()
    }

    private fun applyRematchAccepted() {
        resetMultiplayerGame()
    }

    private fun resetMultiplayerGame() {
        val resetInitialSeconds = initialSeconds ?: return
        val resetIncrementSeconds = incrementSeconds ?: return

        chessGame.resetGame(
            initialSeconds = resetInitialSeconds,
            incrementSeconds = resetIncrementSeconds
        )
        isMultiplayerReady = localPlayerColor != null
        hasIncomingRematchRequest = false
        onRematchReset()
    }
}
