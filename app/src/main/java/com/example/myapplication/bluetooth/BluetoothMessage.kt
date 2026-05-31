package com.example.myapplication.bluetooth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed class BluetoothMessage {
    @Serializable
    @SerialName("MOVE_PLAYED")
    data class MovePlayed(
        val fromRow: Int,
        val fromCol: Int,
        val toRow: Int,
        val toCol: Int,
        val promotionType: String? = null
    ) : BluetoothMessage()

    @Serializable
    @SerialName("GAME_SETUP")
    data class GameSetup(
        val initialSeconds: Int,
        val incrementSeconds: Int,
        val localPlayerIsWhite: Boolean
    ) : BluetoothMessage()

    @Serializable
    @SerialName("CLOCK_SYNC")
    data class ClockSync(
        val whiteTime: Int,
        val blackTime: Int,
        val activeColor: String
    ) : BluetoothMessage()

    @Serializable
    @SerialName("RESIGN")
    data object Resign : BluetoothMessage()

    @Serializable
    @SerialName("REMATCH_REQUEST")
    data object RematchRequest : BluetoothMessage()

    @Serializable
    @SerialName("REMATCH_ACCEPTED")
    data object RematchAccepted : BluetoothMessage()

    @Serializable
    @SerialName("CHAT_MESSAGE")
    data class ChatMessage(
        val text: String
    ) : BluetoothMessage()
}
