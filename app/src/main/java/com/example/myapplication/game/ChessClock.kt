package com.example.myapplication.game

import com.example.myapplication.model.PieceColor

class ChessClock(
    initialSeconds: Int,
    val incrementSeconds: Int
) {

    var whiteTime = initialSeconds
        private set

    var blackTime = initialSeconds
        private set

    var activeColor = PieceColor.WHITE
        private set

    fun switchTurn() {
        if (activeColor == PieceColor.WHITE) {
            whiteTime += incrementSeconds
            activeColor = PieceColor.BLACK
        } else {
            blackTime += incrementSeconds
            activeColor = PieceColor.WHITE
        }
    }

    fun tick() {

        if (isFlagged() != null) return

        if (activeColor == PieceColor.WHITE) {
            whiteTime = maxOf(0, whiteTime - 1)
        } else {
            blackTime = maxOf(0, blackTime - 1)
        }
    }

    fun isFlagged(): PieceColor? {
        return when {
            whiteTime <= 0 -> PieceColor.WHITE
            blackTime <= 0 -> PieceColor.BLACK
            else -> null
        }
    }

    fun synchronize(
        whiteTime: Int,
        blackTime: Int,
        activeColor: PieceColor
    ) {
        this.whiteTime = maxOf(0, whiteTime)
        this.blackTime = maxOf(0, blackTime)
        this.activeColor = activeColor
    }
}
