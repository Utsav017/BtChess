package com.example.myapplication.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStream
import java.util.UUID
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class BluetoothService(
    private val bluetoothAdapter: BluetoothAdapter
) {
    private var serverSocket: BluetoothServerSocket? = null
    private var socket: BluetoothSocket? = null
    private var outputStream: OutputStream? = null
    private val writeLock = Any()
    private var onMessageReceived: (BluetoothMessage) -> Unit = {}
    private var onConnectionStateChanged: (BluetoothConnectionState) -> Unit = {}

    fun setOnMessageReceived(listener: (BluetoothMessage) -> Unit) {
        onMessageReceived = listener
    }

    fun setOnConnectionStateChanged(listener: (BluetoothConnectionState) -> Unit) {
        onConnectionStateChanged = listener
    }

    @SuppressLint("MissingPermission")
    fun startHosting() {
        disconnect()
        onConnectionStateChanged(BluetoothConnectionState.Listening)

        Thread {
            try {
                serverSocket = bluetoothAdapter.listenUsingRfcommWithServiceRecord(
                    SERVICE_NAME,
                    SERVICE_UUID
                )

                val acceptedSocket = serverSocket?.accept()
                if (acceptedSocket != null) {
                    connectSocket(acceptedSocket)
                } else {
                    onConnectionStateChanged(
                        BluetoothConnectionState.Error("No incoming connection received")
                    )
                }
            } catch (exception: IOException) {
                onConnectionStateChanged(
                    BluetoothConnectionState.Error("Hosting failed: ${exception.message}")
                )
            } catch (exception: SecurityException) {
                onConnectionStateChanged(
                    BluetoothConnectionState.Error("Bluetooth permission missing")
                )
            }
        }.start()
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(device: BluetoothDevice) {
        disconnect()
        onConnectionStateChanged(BluetoothConnectionState.Connecting)

        Thread {
            try {
                bluetoothAdapter.cancelDiscovery()
                val clientSocket = device.createRfcommSocketToServiceRecord(SERVICE_UUID)
                clientSocket.connect()
                connectSocket(clientSocket)
            } catch (exception: IOException) {
                onConnectionStateChanged(
                    BluetoothConnectionState.Error("Connection failed: ${exception.message}")
                )
            } catch (exception: SecurityException) {
                onConnectionStateChanged(
                    BluetoothConnectionState.Error("Bluetooth permission missing")
                )
            }
        }.start()
    }

    fun sendMessage(message: BluetoothMessage) {
        sendMessages(listOf(message))
    }

    fun sendMessages(messages: List<BluetoothMessage>) {
        Thread {
            try {
                synchronized(writeLock) {
                    val stream = outputStream
                    if (stream == null) {
                        onConnectionStateChanged(BluetoothConnectionState.Error("Disconnected"))
                        return@Thread
                    }

                    messages.forEach { message ->
                        val jsonMessage = json.encodeToString<BluetoothMessage>(message)
                        stream.write((jsonMessage + "\n").toByteArray(Charsets.UTF_8))
                    }
                    stream.flush()
                }
            } catch (exception: IOException) {
                onConnectionStateChanged(
                    BluetoothConnectionState.Error("Send failed: ${exception.message}")
                )
            } catch (exception: SerializationException) {
                onConnectionStateChanged(
                    BluetoothConnectionState.Error("Failed to encode Bluetooth message")
                )
            }
        }.start()
    }

    fun disconnect() {
        closeSockets()
        onConnectionStateChanged(BluetoothConnectionState.Idle)
    }

    private fun closeSockets() {
        try {
            outputStream?.close()
        } catch (_: IOException) {
        }

        try {
            socket?.close()
        } catch (_: IOException) {
        }

        try {
            serverSocket?.close()
        } catch (_: IOException) {
        }

        outputStream = null
        socket = null
        serverSocket = null
    }

    private fun connectSocket(connectedSocket: BluetoothSocket) {
        socket = connectedSocket
        outputStream = connectedSocket.outputStream

        try {
            serverSocket?.close()
        } catch (_: IOException) {
        }
        serverSocket = null
        onConnectionStateChanged(BluetoothConnectionState.Connected)
        listenForMessages(connectedSocket)
    }
    private fun listenForMessages(connectedSocket: BluetoothSocket) {
        Thread {
            try {
                val reader = BufferedReader(
                    InputStreamReader(connectedSocket.inputStream, Charsets.UTF_8)
                )
                while (true) {
                    val jsonMessage = reader.readLine()
                    if (jsonMessage == null) {
                        onConnectionStateChanged(BluetoothConnectionState.Error("Disconnected"))
                        break
                    }
                    try {
                        val message = json.decodeFromString<BluetoothMessage>(jsonMessage)
                        onMessageReceived(message)
                    } catch (exception: SerializationException) {
                        onConnectionStateChanged(
                            BluetoothConnectionState.Error("Failed to decode Bluetooth message")
                        )
                    } catch (exception: IllegalArgumentException) {
                        onConnectionStateChanged(
                            BluetoothConnectionState.Error("Failed to decode Bluetooth message")
                        )
                    }
                }
            } catch (exception: IOException) {
                onConnectionStateChanged(
                    BluetoothConnectionState.Error("Disconnected")
                )
            } finally {
                closeSockets()
            }
        }.start()
    }
    companion object {
        private const val SERVICE_NAME = "KotlinChessBluetooth"
        private val SERVICE_UUID: UUID = UUID.fromString("12345678-1234-1234-1234-123456789abc")
        private val json = Json {
            classDiscriminator = "type"
            ignoreUnknownKeys = true
        }
    }
}
