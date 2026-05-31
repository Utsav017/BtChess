package com.example.myapplication.game

import com.example.myapplication.logic.MoveValidator
import com.example.myapplication.model.*

class ChessGame {

    val board = Board()
    private val validator = MoveValidator()

    var currentTurn = PieceColor.WHITE
        private set
    var lastMove: Move? = null
        private set
    init {
        board.setupInitialBoard()
    }

    fun makeMove(move: Move): Boolean {
        if (isGameOver) return false
    val piece = board.grid[move.from.row][move.from.col]
        ?: return false

    if (piece.color != currentTurn) {
        return false
    }

    if (!validator.isValidMove(board, move, lastMove)) {
        return false
    }

    val testBoard = board.copy()
    testBoard.movePiece(move)

    if (validator.isKingInCheck(testBoard, currentTurn)) {
        return false
    }

    board.movePiece(move)
        handleCastlingRookMove(move)
        handleEnPassantCapture(move)


        currentTurn =
            if (currentTurn == PieceColor.WHITE)
                PieceColor.BLACK
            else
                PieceColor.WHITE

        if (isCheckmate(currentTurn)) {
            println("Checkmate! $currentTurn loses.")
        }

        if (isStalemate(currentTurn)) {
            println("Stalemate!")
        }

        lastMove = move
        clock.switchTurn()
        return true

}
    fun endGame() {
        isGameOver = true
    }

fun getLegalMoves(position: Position): List<Move> {

    val piece = board.grid[position.row][position.col]
        ?: return emptyList()

    if (piece.color != currentTurn) {
        return emptyList()
    }

    val legalMoves = mutableListOf<Move>()

    for (row in 0..7) {
        for (col in 0..7) {

            val move = Move(
                position,
                Position(row, col)
            )

            if (!validator.isValidMove(board, move, lastMove)) {
                continue
            }

            val testBoard = board.copy()
            testBoard.movePiece(move)

            if (!validator.isKingInCheck(testBoard, currentTurn)) {
                legalMoves.add(move)
            }
        }
    }

    return legalMoves
}
fun requiresPromotion(move: Move): Boolean {

    val piece = board.grid[move.from.row][move.from.col]
        ?: return false

    if (piece.type != PieceType.PAWN) return false

    return (
        piece.color == PieceColor.WHITE && move.to.row == 0
    ) || (
        piece.color == PieceColor.BLACK && move.to.row == 7
    )
}
fun promotePawn(
    position: Position,
    newType: PieceType
) {
    val pawn = board.grid[position.row][position.col] ?: return

    if (pawn.type != PieceType.PAWN) return

    board.grid[position.row][position.col] =
        Piece(newType, pawn.color)
}
    private fun handleCastlingRookMove(move: Move) {

        val piece = board.grid[move.to.row][move.to.col]
            ?: return

        if (piece.type != PieceType.KING) return

        val colDiff = move.to.col - move.from.col

        if (kotlin.math.abs(colDiff) != 2) return

        if (colDiff > 0) {
            // Kingside
            board.movePiece(
                Move(
                    Position(move.to.row, 7),
                    Position(move.to.row, 5)
                )
            )
        } else {
            // Queenside
            board.movePiece(
                Move(
                    Position(move.to.row, 0),
                    Position(move.to.row, 3)
                )
            )
        }
    }
    private fun handleEnPassantCapture(move: Move) {

        val piece = board.grid[move.to.row][move.to.col]
            ?: return

        if (piece.type != PieceType.PAWN) return

        val movedDiagonally =
            move.from.col != move.to.col

        if (!movedDiagonally) return

        val capturedPawnPos = Position(
            move.from.row,
            move.to.col
        )

        val capturedPawn =
            board.grid[capturedPawnPos.row][capturedPawnPos.col]
                ?: return

        if (
            capturedPawn.type == PieceType.PAWN &&
            capturedPawn.color != piece.color
        ) {
            board.grid[capturedPawnPos.row][capturedPawnPos.col] = null
        }
    }
    fun getAllLegalMoves(color: PieceColor): List<Move> {

        val moves = mutableListOf<Move>()

        for (row in 0..7) {
            for (col in 0..7) {

                val piece = board.grid[row][col] ?: continue

                if (piece.color != color) continue

                val from = Position(row, col)

                for (toRow in 0..7) {
                    for (toCol in 0..7) {

                        val move = Move(
                            from,
                            Position(toRow, toCol)
                        )

                        if (!validator.isValidMove(board, move, lastMove)) {
                            continue
                        }

                        val testBoard = board.copy()
                        testBoard.movePiece(move)

                        if (!validator.isKingInCheck(testBoard, color)) {
                            moves.add(move)
                        }
                    }
                }
            }
        }

        return moves
    }
    fun isCheckmate(color: PieceColor): Boolean {

        return validator.isKingInCheck(board, color) &&
                getAllLegalMoves(color).isEmpty()
    }
    fun isStalemate(color: PieceColor): Boolean {

        return !validator.isKingInCheck(board, color) &&
                getAllLegalMoves(color).isEmpty()
    }
    lateinit var clock: ChessClock
        private set
    fun startClock(
        initialSeconds: Int,
        incrementSeconds: Int
    ) {
        clock = ChessClock(
            initialSeconds,
            incrementSeconds
        )
    }
    var isGameOver = false
        private set

    fun resetGame(
        initialSeconds: Int? = null,
        incrementSeconds: Int? = null
    ) {
        board.setupInitialBoard()
        currentTurn = PieceColor.WHITE
        lastMove = null
        isGameOver = false

        if (initialSeconds != null && incrementSeconds != null) {
            startClock(initialSeconds, incrementSeconds)
        }
    }

}
