package com.example.myapplication.model
class Board {

    val grid = Array(8) { arrayOfNulls<Piece>(8) }

    fun setupInitialBoard() {
        clear()
        setupPawns()
        setupBackRows()
    }

    fun clear() {
        for (row in 0..7) {
            for (col in 0..7) {
                grid[row][col] = null
            }
        }
    }

    private fun setupPawns() {
        for (col in 0..7) {
            grid[1][col] = Piece(PieceType.PAWN, PieceColor.BLACK)
            grid[6][col] = Piece(PieceType.PAWN, PieceColor.WHITE)
        }
    }

    private fun setupBackRows() {
        val order = listOf(
            PieceType.ROOK,
            PieceType.KNIGHT,
            PieceType.BISHOP,
            PieceType.QUEEN,
            PieceType.KING,
            PieceType.BISHOP,
            PieceType.KNIGHT,
            PieceType.ROOK
        )

        for (col in 0..7) {
            grid[0][col] = Piece(order[col], PieceColor.BLACK)
            grid[7][col] = Piece(order[col], PieceColor.WHITE)
        }
    }

    fun movePiece(move: Move) {

        val piece = grid[move.from.row][move.from.col]
            ?: return

        piece.hasMoved = true

        grid[move.to.row][move.to.col] = piece
        grid[move.from.row][move.from.col] = null
    }

    fun copy(): Board {
    val newBoard = Board()

    for (row in 0..7) {
        for (col in 0..7) {
            newBoard.grid[row][col] =
                this.grid[row][col]?.copy()
        }
    }

    return newBoard
}

fun findKing(color: PieceColor): Position? {

    for (row in 0..7) {
        for (col in 0..7) {

            val piece = grid[row][col]

            if (
                piece?.type == PieceType.KING &&
                piece.color == color
            ) {
                return Position(row, col)
            }
        }
    }

    return null
}
}
