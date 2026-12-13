package com.example.luigiscasino

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Paint
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.UUID

class LobbyActivity : ComponentActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var playerId: String
    private var playerPseudo: String = ""
    private var roomListener: ListenerRegistration? = null
    private var currentRoomCode: String? = null
    private var isLaunchingGame = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lobby)

        db = FirebaseFirestore.getInstance()
        playerId = UUID.randomUUID().toString()

        val mainLayout = findViewById<View>(R.id.mainLayout)
        val textChangePseudo = findViewById<TextView>(R.id.textChangePseudo)
        val textViewPseudo = findViewById<TextView>(R.id.textViewPseudo)
        val buttonLeave = findViewById<Button>(R.id.buttonLeave)
        val buttonHost = findViewById<Button>(R.id.buttonHost)
        val editCode = findViewById<EditText>(R.id.editTextRoomCode)
        val buttonJoin = findViewById<Button>(R.id.buttonJoin)
        val statusText = findViewById<TextView>(R.id.textViewStatus)
        val buttonStart = findViewById<Button>(R.id.buttonStart)

        buttonLeave.visibility = View.INVISIBLE
        buttonStart.visibility = View.INVISIBLE

        textChangePseudo.paintFlags = textChangePseudo.paintFlags or Paint.UNDERLINE_TEXT_FLAG

        textChangePseudo.setOnClickListener {
            val input = EditText(this)
            input.hint = "Pseudo (optionnel)"
            input.inputType = InputType.TYPE_CLASS_TEXT
            input.filters = arrayOf(InputFilter.LengthFilter(16))

            AlertDialog.Builder(this)
                .setTitle("Changer de pseudo")
                .setView(input)
                .setPositiveButton("Valider") { _, _ ->
                    val typed = input.text.toString().trim()
                    playerPseudo = if (typed.isEmpty()) "Player_${playerId.take(6)}" else typed
                    textViewPseudo.text = playerPseudo
                }
                .setNegativeButton("Annuler", null)
                .show()
        }

        buttonHost.setOnClickListener {
            resolvePseudo()
            textViewPseudo.text = playerPseudo
            hostRoom(statusText)
        }

        buttonJoin.setOnClickListener {
            val raw = editCode.text.toString().trim()
            val code = raw.padStart(5, '0')

            if (code.length == 5 && code.all { it.isDigit() }) {
                resolvePseudo()
                textViewPseudo.text = playerPseudo
                joinRoom(code, statusText)
            } else {
                statusText.text = "Code invalide (5 chiffres)"
                Toast.makeText(this, "Code invalide", Toast.LENGTH_SHORT).show()
            }
        }

        buttonLeave.setOnClickListener {
            leaveRoomIfNeeded()
            buttonLeave.visibility = View.INVISIBLE
            buttonStart.visibility = View.INVISIBLE
            statusText.text = "Statut : en attente"
        }

        buttonStart.setOnClickListener {
            launchGame()
        }

        val buttonRules = findViewById<Button>(R.id.buttonRules)

        buttonRules.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Règles du jeu")
                .setMessage(
                    "OBJECTIF\n" +
                            "Sois le dernier à avoir des pièces.\n\n" +
                            "MISE\n" +
                            "Chaque joueur mise un montant. La mise finale est la moyenne des deux mises : c'est ce que le perdant perd.\n\n" +
                            "PRÉPARATION\n" +
                            "Chaque joueur reçoit 5 cartes face cachée. Tu peux :\n" +
                            "• Révéler une ou plusieurs cartes (tap sur la carte puis Révéler)\n" +
                            "• Échanger des cartes contre de nouvelles (une seule fois)\n" +
                            "• Valider ta main quand tu es prêt\n\n" +
                            "RISQUE DES CARTES CACHÉES\n" +
                            "Garder des cartes cachées = risqué, mais si tu gagnes avec des cartes cachées, tu gagnes plus de pièces !\n" +
                            "• 1 cachée = x1.25  •  2 = x1.5  •  3 = x1.75\n" +
                            "• 4 cachées = x2    •  5 = x3\n\n" +
                            "ORDRE DES MAINS\n" +
                            "Carte haute < Paire < Double Paire < Brelan < Full House < Carré < 5 identiques\n\n" +
                            "ORDRE DES CARTES\n" +
                            "Nuage < Champignon < Fleur < Luigi < Mario < Étoile\n\n" +
                            "MULTIPLICATEURS DE MAIN\n" +
                            "Carte haute x1 • Paire x2 • Double Paire x3\n" +
                            "Brelan x4 • Full House x6 • Carré x8 • 5 identiques x16\n\n" +
                            "PROGRESSION\n" +
                            "Les mises minimum et maximum augmentent à chaque manche."
                )
                .setPositiveButton("Compris !") { _, _ -> }
                .show()
        }
        mainLayout.setOnClickListener { }
    }

    private fun resolvePseudo() {
        if (playerPseudo.isEmpty()) {
            playerPseudo = "Player_${playerId.take(6)}"
            findViewById<TextView>(R.id.textViewPseudo).text = playerPseudo
        }
    }

    private fun hostRoom(statusText: TextView) {
        statusText.text = "Création de room..."
        val roomsRef = db.collection("rooms")

        fun generateAndTry() {
            val code = (1..99998).random().toString().padStart(5, '0')
            val roomDoc = roomsRef.document(code)

            roomDoc.get().addOnSuccessListener { snap ->
                if (snap.exists()) {
                    generateAndTry()
                } else {
                    val data = hashMapOf(
                        "code" to code,
                        "hostId" to playerId,
                        "hostPseudo" to playerPseudo,
                        "hostCoins" to 10,
                        "guestId" to null,
                        "guestPseudo" to null,
                        "guestCoins" to 10,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "phase" to "LOBBY",
                        "round" to 1,
                        "playerLeft" to null
                    )

                    roomDoc.set(data).addOnSuccessListener {
                        currentRoomCode = code
                        statusText.text = "Room créée, code : $code"
                        listenRoom(code, statusText)
                    }.addOnFailureListener {
                        statusText.text = "Erreur création room"
                    }
                }
            }
        }

        generateAndTry()
    }

    private fun joinRoom(code: String, statusText: TextView) {
        statusText.text = "Connexion à la room..."

        val roomDoc = db.collection("rooms").document(code)

        roomDoc.get().addOnSuccessListener { snap ->
            if (!snap.exists()) {
                statusText.text = "Room inexistante"
                return@addOnSuccessListener
            }

            val guestId = snap.getString("guestId")
            if (guestId != null) {
                statusText.text = "Room déjà pleine"
                return@addOnSuccessListener
            }

            val hostPseudo = snap.getString("hostPseudo") ?: ""
            val finalGuestPseudo = if (playerPseudo == hostPseudo) "$playerPseudo (guest)" else playerPseudo

            roomDoc.update(
                mapOf(
                    "guestId" to playerId,
                    "guestPseudo" to finalGuestPseudo
                )
            ).addOnSuccessListener {
                currentRoomCode = code
                statusText.text = "Rejoint room $code"
                listenRoom(code, statusText)
            }.addOnFailureListener {
                statusText.text = "Erreur pour rejoindre"
            }
        }
    }

    private fun launchGame() {
        val roomCode = currentRoomCode ?: return
        val roomDoc = db.collection("rooms").document(roomCode)

        roomDoc.update(
            mapOf(
                "phase" to "READY",
                "round" to 1,
                "betHost" to null,
                "betGuest" to null,
                "betAmount" to 0,
                "bettingTurn" to "host",
                "hostCoins" to 10,
                "guestCoins" to 10,
                "hostReady" to false,
                "guestReady" to false,
                "playerLeft" to null
            )
        ).addOnSuccessListener {
            startGameActivity(roomCode)
        }.addOnFailureListener {
            Toast.makeText(this, "Erreur lancement partie", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startGameActivity(roomCode: String) {
        isLaunchingGame = true
        val intent = Intent(this, GameActivity::class.java).apply {
            putExtra("ROOM_CODE", roomCode)
            putExtra("PLAYER_ID", playerId)
            putExtra("PLAYER_PSEUDO", playerPseudo)
        }
        startActivity(intent)
    }

    private fun listenRoom(roomCode: String, statusText: TextView) {
        val roomDoc = db.collection("rooms").document(roomCode)

        roomListener?.remove()
        roomListener = roomDoc.addSnapshotListener { snapshot, error ->
            if (error != null) {
                statusText.text = "Erreur écoute room : ${error.message}"
                return@addSnapshotListener
            }
            if (snapshot == null || !snapshot.exists()) {
                statusText.text = "Room supprimée"
                findViewById<Button>(R.id.buttonLeave).visibility = View.INVISIBLE
                findViewById<Button>(R.id.buttonStart).visibility = View.INVISIBLE
                currentRoomCode = null
                return@addSnapshotListener
            }
            handleRoomUpdate(snapshot, statusText)
        }
    }

    private fun handleRoomUpdate(snapshot: DocumentSnapshot, statusText: TextView) {
        val code = snapshot.getString("code") ?: "?????"
        val hostId = snapshot.getString("hostId")
        val guestId = snapshot.getString("guestId")
        val hostPseudo = snapshot.getString("hostPseudo") ?: "Personne"
        val guestPseudo = snapshot.getString("guestPseudo") ?: "Personne"
        val phase = snapshot.getString("phase") ?: "LOBBY"

        val hostLabel = if (hostId == playerId) "$hostPseudo (TOI)" else hostPseudo
        val guestLabel = when {
            guestId == null -> "Personne"
            guestId == playerId -> "$guestPseudo (TOI)"
            else -> guestPseudo
        }

        statusText.text = "Room $code\nHost: $hostLabel\nGuest: $guestLabel\nPhase: $phase"

        val buttonLeave = findViewById<Button>(R.id.buttonLeave)
        val buttonStart = findViewById<Button>(R.id.buttonStart)
        val textViewPseudo = findViewById<TextView>(R.id.textViewPseudo)
        textViewPseudo.text = playerPseudo

        val isInRoom = playerId == hostId || playerId == guestId
        buttonLeave.visibility = if (isInRoom) View.VISIBLE else View.INVISIBLE

        val isHost = playerId == hostId
        val roomFull = hostId != null && guestId != null
        buttonStart.visibility = if (isHost && roomFull && phase == "LOBBY") View.VISIBLE else View.INVISIBLE

        if ((phase == "READY" || phase == "BETTING") && isInRoom && !isHost) {
            roomListener?.remove()
            roomListener = null
            startGameActivity(code)
        }
    }

    private fun leaveRoomIfNeeded() {
        if (isLaunchingGame) return
        val roomCode = currentRoomCode ?: return
        val roomDoc = db.collection("rooms").document(roomCode)

        roomDoc.get().addOnSuccessListener { snap ->
            if (!snap.exists()) return@addOnSuccessListener

            val hostId = snap.getString("hostId")
            val guestId = snap.getString("guestId")
            val guestPseudo = snap.getString("guestPseudo")

            when (playerId) {
                hostId -> {
                    if (guestId != null) {
                        val newHostPseudo = guestPseudo?.removeSuffix(" (guest)") ?: guestPseudo
                        roomDoc.update(
                            mapOf(
                                "hostId" to guestId,
                                "hostPseudo" to newHostPseudo,
                                "guestId" to null,
                                "guestPseudo" to null
                            )
                        )
                    } else {
                        roomDoc.delete()
                    }
                }

                guestId -> {
                    roomDoc.update(
                        mapOf(
                            "guestId" to null,
                            "guestPseudo" to null
                        )
                    )
                }
            }
        }

        currentRoomCode = null
        roomListener?.remove()
        roomListener = null
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!isLaunchingGame) {
            leaveRoomIfNeeded()
        }
        isLaunchingGame = false
    }
}