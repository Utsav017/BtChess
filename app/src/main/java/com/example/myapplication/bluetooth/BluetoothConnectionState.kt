package com.example.myapplication.bluetooth

sealed class BluetoothConnectionState {
    data object Idle : BluetoothConnectionState()
    data object Listening : BluetoothConnectionState()
    data object Connecting : BluetoothConnectionState()
    data object Connected : BluetoothConnectionState()
    data class Error(val message: String) : BluetoothConnectionState()
}
