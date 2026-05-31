package com.example.myapplication.logic

import com.example.myapplication.model.*
class MoveValidator {

    fun isValidMove(
    board: Board,
    move: Move,
    lastMove: Move? = null
): Boolean {

    val piece = board.grid[move.from.row][move.from.col]
        ?: return false

    val targetPiece = board.grid[move.to.row][move.to.col]

    if (targetPiece != null && targetPiece.color == piece.color) {
        return false
    }
    return when (piece.type) {
        PieceType.PAWN -> validatePawnMove(board, move, piece, lastMove)
        PieceType.ROOK -> validateRookMove(board, move)
        PieceType.KNIGHT -> validateKnightMove(move)
        PieceType.BISHOP -> validateBishopMove(board, move)
        PieceType.QUEEN -> validateQueenMove(board, move)
        PieceType.KING -> validateKingMove(board, move)
    }
}

private fun validatePawnMove(
    board: Board,
    move: Move,
    piece: Piece,
    lastMove: Move?
): Boolean {

    val direction = if (piece.color == PieceColor.WHITE) -1 else 1
    val startRow = if (piece.color == PieceColor.WHITE) 6 else 1

    val rowDiff = move.to.row - move.from.row
    val colDiff = move.to.col - move.from.col

    val targetPiece = board.grid[move.to.row][move.to.col]

    // Forward 1
    if (colDiff == 0 &&
        rowDiff == direction &&
        targetPiece == null
    ) {
        return true
    }

    // Forward 2 from starting row
    if (colDiff == 0 &&
        move.from.row == startRow &&
        rowDiff == 2 * direction &&
        targetPiece == null &&
        board.grid[move.from.row + direction][move.from.col] == null
    ) {
        return true
    }

    // Diagonal Capture
    if (kotlin.math.abs(colDiff) == 1 &&
        rowDiff == direction &&
        targetPiece != null &&
        targetPiece.color != piece.color
    ) {
        return true
    }
    if (validateEnPassant(board, move, piece, lastMove)) {
        return true
    }
    return false
}

    private fun validateRookMove(
    board: Board,
    move: Move
    ): Boolean {

    val sameRow = move.from.row == move.to.row
    val sameCol = move.from.col == move.to.col

    if (!sameRow && !sameCol) return false

    if (sameRow) {
        val start = minOf(move.from.col, move.to.col) + 1
        val end = maxOf(move.from.col, move.to.col)

        for (col in start until end) {
            if (board.grid[move.from.row][col] != null) return false
        }
    }

    if (sameCol) {
        val start = minOf(move.from.row, move.to.row) + 1
        val end = maxOf(move.from.row, move.to.row)

        for (row in start until end) {
            if (board.grid[row][move.from.col] != null) return false
        }
    }

    return true
}
private fun validateKnightMove(
    move: Move
): Boolean {

    val rowDiff = kotlin.math.abs(move.to.row - move.from.row)
    val colDiff = kotlin.math.abs(move.to.col - move.from.col)

    return (rowDiff == 2 && colDiff == 1) ||
           (rowDiff == 1 && colDiff == 2)
}

private fun validateBishopMove(
    board: Board,
    move: Move
): Boolean {

    val rowDiff = move.to.row - move.from.row
    val colDiff = move.to.col - move.from.col

    if (kotlin.math.abs(rowDiff) != kotlin.math.abs(colDiff)) {
        return false
    }

    val rowStep = if (rowDiff > 0) 1 else -1
    val colStep = if (colDiff > 0) 1 else -1

    var row = move.from.row + rowStep
    var col = move.from.col + colStep

    while (row != move.to.row && col != move.to.col) {
        if (board.grid[row][col] != null) return false

        row += rowStep
        col += colStep
    }

    return true
}
private fun validateQueenMove(
    board: Board,
    move: Move
): Boolean {

    return validateRookMove(board, move) ||
           validateBishopMove(board, move)
}
    private fun validateKingMove(
        board: Board,
        move: Move
    ): Boolean {

        val rowDiff = kotlin.math.abs(move.to.row - move.from.row)
        val colDiff = kotlin.math.abs(move.to.col - move.from.col)

        if (
            rowDiff <= 1 &&
            colDiff <= 1 &&
            !(rowDiff == 0 && colDiff == 0)
        ) {
            return true
        }

        return validateCastling(board, move)
    }
//-------------------------------------------------------
fun isKingInCheck(
    board: Board,
    color: PieceColor
): Boolean {

    val kingPos = board.findKing(color) ?: return false

    for (row in 0..7) {
        for (col in 0..7) {

            val piece = board.grid[row][col] ?: continue

            if (piece.color == color) continue

            val enemyMove = Move(
                Position(row, col),
                kingPos
            )

            if (isValidMove(board, enemyMove)) {
                return true
            }
        }
    }

    return false
}
    private fun validateCastling(
        board: Board,
        move: Move
    ): Boolean {

        val king = board.grid[move.from.row][move.from.col]
            ?: return false

        if (king.hasMoved) return false

        if (move.from.row != move.to.row) return false

        val colDiff = move.to.col - move.from.col

        if (kotlin.math.abs(colDiff) != 2) return false

        val rookCol = if (colDiff > 0) 7 else 0
        val rook = board.grid[move.from.row][rookCol]
            ?: return false

        if (
            rook.type != PieceType.ROOK ||
            rook.color != king.color ||
            rook.hasMoved
        ) {
            return false
        }

        val start = minOf(move.from.col, rookCol) + 1
        val end = maxOf(move.from.col, rookCol)

        for (col in start until end) {
            if (board.grid[move.from.row][col] != null) {
                return false
            }
        }

        return true
    }
    private fun validateEnPassant(
        board: Board,
        move: Move,
        piece: Piece,
        lastMove: Move?
    ): Boolean {

        if (lastMove == null) return false

        val rowDiff = move.to.row - move.from.row
        val colDiff = move.to.col - move.from.col

        val direction =
            if (piece.color == PieceColor.WHITE) -1 else 1

        if (
            kotlin.math.abs(colDiff) != 1 ||
            rowDiff != direction
        ) {
            return false
        }

        val adjacentPos = Position(
            move.from.row,
            move.to.col
        )

        val adjacentPawn =
            board.grid[adjacentPos.row][adjacentPos.col]
                ?: return false

        if (
            adjacentPawn.type != PieceType.PAWN ||
            adjacentPawn.color == piece.color
        ) {
            return false
        }

        val lastMovedPiece =
            board.grid[lastMove.to.row][lastMove.to.col]

        return (
                lastMove.to == adjacentPos &&
                        lastMovedPiece?.type == PieceType.PAWN &&
                        kotlin.math.abs(lastMove.to.row - lastMove.from.row) == 2
                )
    }
}