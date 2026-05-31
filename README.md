# BtChess ♟️

BtChess is an Android-based chess application developed using **Kotlin** and **Jetpack Compose**. The application supports both local chess gameplay and real-time Bluetooth multiplayer between two Android devices without requiring an internet connection.

## Features

### Chess Features

* Complete chess rule implementation
* Legal move validation
* Castling
* En Passant
* Pawn Promotion
* Check Detection
* Checkmate Detection
* Stalemate Detection
* Chess Clock Support

### Multiplayer Features

* Bluetooth Multiplayer
* Real-Time Move Synchronization
* Turn Synchronization
* Clock Synchronization
* Promotion Synchronization
* Resign Functionality
* Rematch Support
* Disconnect Handling
* Automatic Board Orientation Based on Player Color

### User Interface

* Built using Jetpack Compose
* Simple and responsive design
* Time control selection
* Bluetooth device selection interface

---

## Technologies Used

* Kotlin
* Jetpack Compose
* Android SDK
* BluetoothSocket API
* Kotlinx Serialization
* Gradle

---

## Project Structure

```text
app/
├── bluetooth/
│   ├── BluetoothConnectionState.kt
│   ├── BluetoothGameManager.kt
│   ├── BluetoothMessage.kt
│   └── BluetoothService.kt
│
├── game/
│   ├── ChessClock.kt
│   └── ChessGame.kt
│
├── logic/
│   └── MoveValidator.kt
│
├── model/
│   ├── Board.kt
│   ├── Move.kt
│   ├── Piece.kt
│   └── Position.kt
│
├── ui/
│   └── theme/
│
└── MainActivity.kt
```

---

## How to Run

### Requirements

* Android Studio
* Android SDK
* Android device with Bluetooth support

### Steps

1. Clone the repository.
2. Open the project in Android Studio.
3. Sync Gradle dependencies.
4. Build and run the application on an Android device.
5. For Bluetooth multiplayer, pair two devices before starting a game.

---

## Screenshots

* Home Screen
* ![Home Screen](screenshots/homescreen.png)
* Time Control Selection
* ![Time Control Selection](screenshots/timecontrolselection.png)
* Local Multiplayer Game
* ![Local Multiplayer Game](screenshots/localmultiplayergame.png)
* Bluetooth Multiplayer Setup
* ![Bluetooth Multiplayer Setup](screenshots/bluetoothmultiplayersetup.png)
* Device Selection Screen
* ![Device Selection Screen](screenshots/deviceselectionscreen.png)
* Multiplayer Gameplay
* ![Multiplayer Gameplay](screenshots/multiplayergameplay.png)
* Pawn Promotion Dialog
* ![Pawn Promotion Dialog](screenshots/Pawnpromotiondialog.png)

---

## Future Improvements

* Internet Multiplayer
* AI Opponent
* Move History
* PGN Export
* Cloud Save Support
* Reconnect Recovery
* Spectator Mode
* Sound Effects and Animations

---

## Academic Information

**Project Title:** BtChess: Bluetooth Based Multiplayer Chess Application

**Course:** Bachelor of Computer Application (BCA) Hons

**Institute:** Institute of Computer Science (ICS)

**University:** Samrat Vikramaditya Vishwavidyalaya, Ujjain

**Year:** 2026

---

## Author

**Shivansh Gupta**

BCA (Hons) Student
Institute of Computer Science
Samrat Vikramaditya Vishwavidyalaya, Ujjain
