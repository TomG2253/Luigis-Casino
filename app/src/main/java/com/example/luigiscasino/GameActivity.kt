package com.example.luigiscasino

import android.app.AlertDialog
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class GameActivity : ComponentActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var roomCode: String
    private lateinit var playerId: String
    private lateinit var playerPseudo: String
    private var isTestMode: Boolean = false
    private var isHost: Boolean = false
    private var gameListener: ListenerRegistration? = null
    private var countDownTimer: CountDownTimer? = null

    private lateinit var textPlayerPseudo: TextView
    private lateinit var textOpponentPseudo: TextView
    private lateinit var textPlayerCoins: TextView
    private lateinit var textOpponentCoins: TextView
    private lateinit var textGameStatus: TextView
    private lateinit var textTimer: TextView
    private lateinit var seekBarBet: SeekBar
    private lateinit var textBetAmount: TextView
    private lateinit var buttonValidate: Button
    private lateinit var buttonReveal: Button
    private lateinit var buttonSwap: Button
    private lateinit var buttonReady: Button
    private lateinit var buttonQuit: ImageButton
    private lateinit var boardOpponent: FrameLayout
    private lateinit var deckContainer: FrameLayout
    private lateinit var deckInner: FrameLayout

    private lateinit var showdownPlayerLayout: LinearLayout
    private lateinit var showdownOpponentLayout: LinearLayout
    private lateinit var imagePlayerResult: ImageView
    private lateinit var imagePlayerHand: ImageView
    private lateinit var imageOpponentResult: ImageView
    private lateinit var imageOpponentHand: ImageView
    private lateinit var imagePlayerBlind: ImageView
    private lateinit var imageOpponentBlind: ImageView
    private lateinit var layoutPlayerStars: LinearLayout
    private lateinit var layoutOpponentStars: LinearLayout
    private lateinit var textPlayerStars: TextView
    private lateinit var textOpponentStars: TextView

    private lateinit var textRoundBet: TextView
    private lateinit var betAmountLayout: LinearLayout
    private lateinit var textBetFinal: TextView

    private val playerCardViews   = arrayOfNulls<ImageView>(5)
    private val opponentCardViews = arrayOfNulls<ImageView>(5)
    private val deckCardViews     = arrayOfNulls<ImageView>(4)

    private var localHand          = MutableList(5) { "verso" }
    private var localFaceUp        = MutableList(5) { false }
    private var selectedCards      = mutableSetOf<Int>()
    private var hasSwapped         = false
    private var currentPhase       = ""
    private var currentBettingTurn = ""
    private var minBetPercent      = 10
    private var maxBetPercent      = 90
    private var currentBetPercent  = 50
    private var poorerCoins        = 10
    private var timerRunning       = false
    private var leftDialogShown    = false
    private var prepTurn           = "host"
    private var blindTurn          = "host"
    private var playerStars        = 0
    private var opponentStars      = 0
    private var prepPhaseReady     = false

    private val CARD_W = 60
    private val CARD_H = 84

    companion object {
        val SYMBOL_TO_DRAWABLE = mapOf(
            "mario"    to R.drawable.luigi_card_mario,
            "luigi"    to R.drawable.luigi_card_luigi,
            "star"     to R.drawable.luigi_card_star,
            "mushroom" to R.drawable.luigi_card_mushroom,
            "flower"   to R.drawable.luigi_card_flower,
            "cloud"    to R.drawable.luigi_card_cloud,
            "verso"    to R.drawable.luigi_card_verso
        )
        val SYMBOL_TO_RETURN_DRAWABLE = mapOf(
            "mario"    to R.drawable.luigi_card_mario_return,
            "luigi"    to R.drawable.luigi_card_luigi_return,
            "star"     to R.drawable.luigi_card_star_return,
            "mushroom" to R.drawable.luigi_card_mushroom_return,
            "flower"   to R.drawable.luigi_card_flower_return,
            "cloud"    to R.drawable.luigi_card_cloud_return,
            "verso"    to R.drawable.luigi_card_verso_return
        )
        val FULL_DECK = listOf(
            "mario","mario","mario","mario","mario",
            "luigi","luigi","luigi","luigi","luigi",
            "star","star","star","star","star",
            "mushroom","mushroom","mushroom","mushroom","mushroom",
            "flower","flower","flower","flower","flower",
            "cloud","cloud","cloud","cloud","cloud"
        )
        val SYMBOL_STRENGTH = mapOf(
            "cloud" to 1, "mushroom" to 2, "flower" to 3,
            "luigi" to 4, "mario" to 5, "star" to 6
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_game)

        roomCode     = intent.getStringExtra("ROOM_CODE")     ?: "00000"
        playerId     = intent.getStringExtra("PLAYER_ID")     ?: ""
        playerPseudo = intent.getStringExtra("PLAYER_PSEUDO") ?: "Joueur"
        isTestMode   = intent.getBooleanExtra("IS_TEST_MODE", false)

        db = FirebaseFirestore.getInstance()

        boardOpponent          = findViewById(R.id.boardOpponent)
        textPlayerPseudo       = findViewById(R.id.textPlayerPseudo)
        textOpponentPseudo     = findViewById(R.id.textOpponentPseudo)
        textPlayerCoins        = findViewById(R.id.textPlayerCoins)
        textOpponentCoins      = findViewById(R.id.textOpponentCoins)
        textGameStatus         = findViewById(R.id.textGameStatus)
        textTimer              = findViewById(R.id.textTimer)
        seekBarBet             = findViewById(R.id.seekBarBet)
        textBetAmount          = findViewById(R.id.textBetAmount)
        buttonValidate         = findViewById(R.id.buttonValidate)
        buttonReveal           = findViewById(R.id.buttonReveal)
        buttonSwap             = findViewById(R.id.buttonSwap)
        buttonReady            = findViewById(R.id.buttonReady)
        buttonQuit             = findViewById(R.id.buttonQuit)
        deckContainer          = findViewById(R.id.deckContainer)
        deckInner              = findViewById(R.id.deckInner)
        showdownPlayerLayout   = findViewById(R.id.showdownPlayerLayout)
        showdownOpponentLayout = findViewById(R.id.showdownOpponentLayout)
        imagePlayerResult      = findViewById(R.id.imagePlayerResult)
        imagePlayerHand        = findViewById(R.id.imagePlayerHand)
        imageOpponentResult    = findViewById(R.id.imageOpponentResult)
        imageOpponentHand      = findViewById(R.id.imageOpponentHand)
        imagePlayerBlind       = findViewById(R.id.imagePlayerBlind)
        imageOpponentBlind     = findViewById(R.id.imageOpponentBlind)
        layoutPlayerStars      = findViewById(R.id.layoutPlayerStars)
        layoutOpponentStars    = findViewById(R.id.layoutOpponentStars)
        textPlayerStars        = findViewById(R.id.textPlayerStars)
        textOpponentStars      = findViewById(R.id.textOpponentStars)
        textRoundBet           = findViewById(R.id.textRoundBet)
        betAmountLayout        = findViewById(R.id.betAmountLayout)
        textBetFinal           = findViewById(R.id.textBetFinal)

        for (i in 0..4) {
            playerCardViews[i]   = findViewById(resources.getIdentifier("playerCard$i", "id", packageName))
            opponentCardViews[i] = findViewById(resources.getIdentifier("oppCard$i",    "id", packageName))
        }

        buildDeckVisual()
        textPlayerPseudo.text = playerPseudo

        for (i in 0..4) {
            val index = i
            playerCardViews[i]?.setOnClickListener { onPlayerCardClick(index) }
        }

        ViewCompat.setOnApplyWindowInsetsListener(boardOpponent) { view, insets ->
            val topInset = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            view.setPadding(view.paddingLeft, topInset + 8, view.paddingRight, view.paddingBottom)
            insets
        }

        buttonReveal.setOnClickListener { onReveal() }
        buttonSwap.setOnClickListener { onSwap() }

        buttonQuit.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Quitter la partie")
                .setMessage("Es-tu sûr de vouloir quitter ?")
                .setPositiveButton("Oui") { _, _ -> notifyOpponentAndLeave(); finish() }
                .setNegativeButton("Non", null)
                .show()
        }

        listenGame()
    }

    // -------------------------
    // DECK VISUEL
    // -------------------------
    private fun buildDeckVisual() {
        deckInner.removeAllViews()
        for (i in 0..3) {
            val card = ImageView(this)
            card.setImageResource(R.drawable.luigi_card_verso)
            card.scaleType = ImageView.ScaleType.FIT_XY
            val params = FrameLayout.LayoutParams(dpToPx(CARD_W), dpToPx(CARD_H))
            params.leftMargin = dpToPx(i * 2)
            params.topMargin  = dpToPx(i * 2)
            card.layoutParams = params
            deckInner.addView(card)
            deckCardViews[i] = card
        }
    }

    private fun animateCardFromDeck(targetView: ImageView, onEnd: () -> Unit) {
        val topCard = deckCardViews[3]
        if (topCard == null) { onEnd(); return }
        val deckLoc   = IntArray(2); deckInner.getLocationInWindow(deckLoc)
        val targetLoc = IntArray(2); targetView.getLocationInWindow(targetLoc)
        topCard.animate()
            .translationX((targetLoc[0] - deckLoc[0]).toFloat())
            .translationY((targetLoc[1] - deckLoc[1]).toFloat())
            .setDuration(350)
            .withEndAction { topCard.translationX = 0f; topCard.translationY = 0f; onEnd() }
            .start()
    }

    private fun animateCardToDeck(sourceView: ImageView, onEnd: () -> Unit) {
        val topCard = deckCardViews[3]
        if (topCard == null) { onEnd(); return }
        val sourceLoc = IntArray(2); sourceView.getLocationInWindow(sourceLoc)
        val deckLoc   = IntArray(2); deckInner.getLocationInWindow(deckLoc)
        val ghost = ImageView(this)
        ghost.setImageDrawable(sourceView.drawable)
        ghost.scaleType = ImageView.ScaleType.FIT_XY
        deckInner.addView(ghost, FrameLayout.LayoutParams(dpToPx(CARD_W), dpToPx(CARD_H)))
        ghost.animate()
            .translationX((deckLoc[0] - sourceLoc[0]).toFloat())
            .translationY((deckLoc[1] - sourceLoc[1]).toFloat())
            .setDuration(300)
            .withEndAction { deckInner.removeView(ghost); onEnd() }
            .start()
    }

    private fun animateDealCards(onEnd: () -> Unit) {
        val total = 5
        var done = 0
        for (i in 0..4) {
            val card = playerCardViews[i]
            if (card == null) {
                done++
                if (done == total) onEnd()
                continue
            }
            android.os.Handler(mainLooper).postDelayed({
                animateCardFromDeck(card) {
                    done++
                    if (done == total) onEnd()
                }
            }, i * 120L)
        }
    }

    // -------------------------
    // QUITTER
    // -------------------------
    private fun notifyOpponentAndLeave() {
        gameListener?.remove(); gameListener = null
        countDownTimer?.cancel()
        db.collection("rooms").document(roomCode).update("playerLeft", playerPseudo)
    }

    // -------------------------
    // BLIND UI
    // -------------------------
    private fun updateBlindUI(bt: String) {
        val myBlind = (isHost && bt == "host") || (!isHost && bt == "guest")
        imagePlayerBlind.visibility   = if (myBlind)  View.VISIBLE else View.GONE
        imageOpponentBlind.visibility = if (!myBlind) View.VISIBLE else View.GONE
    }

    // -------------------------
    // ÉTOILES UI
    // -------------------------
    private fun updateStarsUI() {
        layoutPlayerStars.visibility   = if (playerStars   > 0) View.VISIBLE else View.GONE
        layoutOpponentStars.visibility = if (opponentStars > 0) View.VISIBLE else View.GONE
        textPlayerStars.text   = playerStars.toString()
        textOpponentStars.text = opponentStars.toString()
    }

    // -------------------------
    // BANDEAU MISE
    // -------------------------
    private fun updateRoundBanner(round: Int, betAmount: Int?) {
        textRoundBet.text = if (betAmount != null) "Manche $round : $betAmount" else "Manche $round"
        betAmountLayout.visibility = if (betAmount != null) View.VISIBLE else View.GONE
        if (betAmount != null) textBetFinal.text = ""
    }

    // -------------------------
    // LISTENER FIRESTORE
    // -------------------------
    private fun listenGame() {
        val roomDoc = db.collection("rooms").document(roomCode)
        gameListener = roomDoc.addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener

            val playerLeft = snapshot.getString("playerLeft")
            if (!playerLeft.isNullOrEmpty() && playerLeft != playerPseudo && !leftDialogShown) {
                leftDialogShown = true
                countDownTimer?.cancel(); gameListener?.remove(); gameListener = null
                AlertDialog.Builder(this)
                    .setTitle("$playerLeft a quitté la partie")
                    .setPositiveButton("OK") { _, _ -> finish() }
                    .setCancelable(false).show()
                return@addSnapshotListener
            }

            val hostId  = snapshot.getString("hostId")  ?: return@addSnapshotListener
            val guestId = snapshot.getString("guestId") ?: return@addSnapshotListener
            isHost = (playerId == hostId)

            val hostPseudo  = snapshot.getString("hostPseudo")  ?: "Host"
            val guestPseudo = snapshot.getString("guestPseudo") ?: "Guest"
            textOpponentPseudo.text = if (isHost) guestPseudo else hostPseudo

            val hostCoins  = snapshot.getLong("hostCoins")?.toInt()  ?: 10
            val guestCoins = snapshot.getLong("guestCoins")?.toInt() ?: 10
            textPlayerCoins.text   = if (isHost) hostCoins.toString()  else guestCoins.toString()
            textOpponentCoins.text = if (isHost) guestCoins.toString() else hostCoins.toString()

            val hostStars  = snapshot.getLong("hostStars")?.toInt()  ?: 0
            val guestStars = snapshot.getLong("guestStars")?.toInt() ?: 0
            playerStars   = if (isHost) hostStars  else guestStars
            opponentStars = if (isHost) guestStars else hostStars
            updateStarsUI()

            val round     = snapshot.getLong("round")?.toInt() ?: 1
            poorerCoins   = minOf(hostCoins, guestCoins)
            minBetPercent = minOf(10 + (round - 1), 20)
            maxBetPercent = minOf(90 + (round - 1), 100)

            val phase = snapshot.getString("phase") ?: return@addSnapshotListener
            currentBettingTurn = snapshot.getString("bettingTurn") ?: "host"
            prepTurn           = snapshot.getString("prepTurn")    ?: "host"
            blindTurn          = snapshot.getString("blindTurn")   ?: if (round % 2 == 1) "host" else "guest"

            updateBlindUI(blindTurn)

            val betAmount  = snapshot.getLong("betAmount")?.toInt()
            val betsPlaced = snapshot.getLong("betsPlaced")?.toInt() ?: 0
            updateRoundBanner(round, if (betsPlaced >= 2 && betAmount != null) betAmount else null)

            val myHandRaw = if (isHost)
                (snapshot.get("hostHand") as? List<*>)?.map { it.toString() }
            else
                (snapshot.get("guestHand") as? List<*>)?.map { it.toString() }
            if (myHandRaw != null) localHand = myHandRaw.toMutableList()

            if (phase != currentPhase) {
                currentPhase = phase
                countDownTimer?.cancel(); timerRunning = false
                selectedCards.clear(); resetCardSelections()
                when (phase) {
                    "READY"    -> enterReadyPhase(snapshot)
                    "BETTING"  -> enterBettingPhase(snapshot, round)
                    "PREP"     -> enterPrepPhase(snapshot)
                    "SHOWDOWN" -> handleShowdown(snapshot)
                    "ENDED"    -> handleEnded(snapshot)
                }
            } else {
                when (phase) {
                    "READY"    -> updateReadyUI(snapshot)
                    "BETTING"  -> updateBettingUI(snapshot)
                    "PREP"     -> updatePrepUI(snapshot)
                    "SHOWDOWN" -> updateShowdownUI(snapshot)
                }
            }
        }
    }

    // -------------------------
    // PHASE READY
    // -------------------------
    private fun enterReadyPhase(snapshot: com.google.firebase.firestore.DocumentSnapshot) {
        hideAllCards()
        hideShowdownResults()
        deckContainer.visibility  = View.INVISIBLE
        seekBarBet.visibility     = View.GONE
        textBetAmount.visibility  = View.GONE
        textTimer.visibility      = View.GONE
        buttonValidate.visibility = View.GONE
        buttonSwap.visibility     = View.GONE
        buttonReveal.visibility   = View.GONE
        buttonReady.visibility    = View.VISIBLE
        buttonReady.isEnabled     = true
        buttonReady.text          = "✅ PRÊT"
        textGameStatus.visibility = View.VISIBLE
        textGameStatus.text       = "Prêt ?"

        buttonReady.setOnClickListener {
            buttonReady.isEnabled = false
            buttonReady.text      = "En attente..."
            val readyField = if (isHost) "hostReady" else "guestReady"
            db.collection("rooms").document(roomCode)
                .update(readyField, true)
                .addOnSuccessListener { checkBothReadyForRound() }
        }
    }

    private fun updateReadyUI(snapshot: com.google.firebase.firestore.DocumentSnapshot) {
        val hostReady  = snapshot.getBoolean("hostReady")  ?: false
        val guestReady = snapshot.getBoolean("guestReady") ?: false
        if (hostReady && guestReady && isHost) {
            val round = snapshot.getLong("round")?.toInt() ?: 1
            val bt    = if (round % 2 == 1) "host" else "guest"
            db.collection("rooms").document(roomCode).update(mapOf(
                "hostReady"   to false,
                "guestReady"  to false,
                "bettingTurn" to bt,
                "betsPlaced"  to 0,
                "betAmount"   to null,
                "phase"       to "BETTING"
            ))
        }
    }

    private fun checkBothReadyForRound() {
        db.collection("rooms").document(roomCode).get().addOnSuccessListener { snap ->
            val hostReady  = snap.getBoolean("hostReady")  ?: false
            val guestReady = snap.getBoolean("guestReady") ?: false
            if (hostReady && guestReady && isHost) {
                val round = snap.getLong("round")?.toInt() ?: 1
                val bt    = if (round % 2 == 1) "host" else "guest"
                db.collection("rooms").document(roomCode).update(mapOf(
                    "hostReady"   to false,
                    "guestReady"  to false,
                    "bettingTurn" to bt,
                    "betsPlaced"  to 0,
                    "betAmount"   to null,
                    "phase"       to "BETTING"
                ))
            }
        }
    }

    // -------------------------
    // PHASE BETTING
    // -------------------------
    private fun enterBettingPhase(snapshot: com.google.firebase.firestore.DocumentSnapshot, round: Int) {
        hideAllCards()
        hideShowdownResults()
        deckContainer.visibility  = View.INVISIBLE
        buttonReady.visibility    = View.GONE
        buttonReveal.visibility   = View.GONE
        buttonSwap.visibility     = View.GONE
        textGameStatus.visibility = View.VISIBLE
        timerRunning              = false

        seekBarBet.max      = 100
        seekBarBet.progress = 50
        currentBetPercent   = 50

        seekBarBet.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar, progress: Int, fromUser: Boolean) {
                val clamped = progress.coerceIn(minBetPercent, maxBetPercent)
                if (clamped != progress) sb.progress = clamped
                currentBetPercent = clamped
                updateBetDisplay()
            }
            override fun onStartTrackingTouch(sb: SeekBar) {}
            override fun onStopTrackingTouch(sb: SeekBar) {}
        })

        buttonValidate.setOnClickListener { onValidateBet() }
        updateBettingUI(snapshot)
    }

    private fun updateBettingUI(snapshot: com.google.firebase.firestore.DocumentSnapshot) {
        val hostPseudo  = snapshot.getString("hostPseudo")  ?: "Host"
        val guestPseudo = snapshot.getString("guestPseudo") ?: "Guest"
        val betHost     = snapshot.getLong("betHost")?.toInt()
        val betGuest    = snapshot.getLong("betGuest")?.toInt()
        val betsPlaced  = snapshot.getLong("betsPlaced")?.toInt() ?: 0
        val round       = snapshot.getLong("round")?.toInt() ?: 1
        val bt          = if (round % 2 == 1) "host" else "guest"

        if (betsPlaced >= 2 && betHost != null && betGuest != null && isHost) {
            val finalBet = maxOf(1, (betHost + betGuest) / 2)
            distributeCards(finalBet, bt)
            return
        }

        val isMyTurn      = (isHost && currentBettingTurn == "host") || (!isHost && currentBettingTurn == "guest")
        val bettingPseudo = if (currentBettingTurn == "host") hostPseudo else guestPseudo

        seekBarBet.visibility     = if (isMyTurn) View.VISIBLE else View.GONE
        textBetAmount.visibility  = if (isMyTurn) View.VISIBLE else View.GONE
        seekBarBet.isEnabled      = isMyTurn
        buttonValidate.isEnabled  = isMyTurn
        buttonValidate.visibility = View.VISIBLE

        if (isMyTurn && !timerRunning) {
            timerRunning = true
            updateBetDisplay()
            textGameStatus.text = "À toi de miser !"
            startTimer(30) { autoValidateBet() }
        } else if (!isMyTurn) {
            countDownTimer?.cancel(); timerRunning = false
            textTimer.visibility = View.GONE
            textGameStatus.text  = "En attente de $bettingPseudo..."
        }
    }

    private fun updateBetDisplay() {
        val amount = maxOf(1, poorerCoins * currentBetPercent / 100)
        textBetAmount.text = "$amount pièces ($currentBetPercent%)"
    }

    private fun onValidateBet() {
        countDownTimer?.cancel(); timerRunning = false
        val amount   = maxOf(1, poorerCoins * currentBetPercent / 100)
        val field    = if (isHost) "betHost" else "betGuest"
        val nextTurn = if (currentBettingTurn == "host") "guest" else "host"
        seekBarBet.isEnabled = false; buttonValidate.isEnabled = false

        db.collection("rooms").document(roomCode).get().addOnSuccessListener { snap ->
            val betsPlaced = snap.getLong("betsPlaced")?.toInt() ?: 0
            db.collection("rooms").document(roomCode).update(mapOf(
                field         to amount,
                "bettingTurn" to nextTurn,
                "betsPlaced"  to betsPlaced + 1
            ))
        }
    }

    private fun autoValidateBet() { currentBetPercent = 50; onValidateBet() }

    // -------------------------
    // DISTRIBUTION
    // -------------------------
    private fun distributeCards(finalBet: Int, bt: String) {
        val shuffled      = FULL_DECK.shuffled().toMutableList()
        val hostHand      = shuffled.subList(0, 5).toList()
        val guestHand     = shuffled.subList(5, 10).toList()
        val remainingDeck = shuffled.subList(10, shuffled.size).toList()
        db.collection("rooms").document(roomCode).update(mapOf(
            "hostHand"      to hostHand,
            "guestHand"     to guestHand,
            "deck"          to remainingDeck,
            "hostFaceUp"    to listOf(false,false,false,false,false),
            "guestFaceUp"   to listOf(false,false,false,false,false),
            "hostCanSwap"   to true,
            "guestCanSwap"  to true,
            "hostReady"     to false,
            "guestReady"    to false,
            "hostTimedOut"  to false,
            "guestTimedOut" to false,
            "betAmount"     to finalBet,
            "betHost"       to null,
            "betGuest"      to null,
            "blindTurn"     to bt,
            "prepTurn"      to bt,
            "betsPlaced"    to 2,
            "phase"         to "PREP"
        ))
    }

    // -------------------------
    // PHASE PREP
    // -------------------------
    private fun enterPrepPhase(snapshot: com.google.firebase.firestore.DocumentSnapshot) {
        val betAmount = snapshot.getLong("betAmount")?.toInt() ?: 0
        prepTurn  = snapshot.getString("prepTurn")  ?: "host"
        blindTurn = snapshot.getString("blindTurn") ?: "host"

        hideShowdownResults()
        buttonReady.visibility    = View.GONE
        seekBarBet.visibility     = View.GONE
        textBetAmount.visibility  = View.GONE
        buttonValidate.visibility = View.GONE
        buttonReveal.visibility   = View.GONE
        buttonSwap.visibility     = View.GONE
        textTimer.visibility      = View.GONE
        deckContainer.visibility  = View.VISIBLE
        textGameStatus.visibility = View.VISIBLE

        countDownTimer?.cancel()
        timerRunning   = false
        hasSwapped     = false
        prepPhaseReady = false
        selectedCards.clear()
        resetCardSelections()
        localFaceUp = MutableList(5) { false }

        buildDeckVisual()

        showPlayerCards()
        animateDealCards {
            prepPhaseReady = true
            updatePrepTurnUI(betAmount)
        }
        android.os.Handler(mainLooper).postDelayed({
            if (!prepPhaseReady) {
                prepPhaseReady = true
                updatePrepTurnUI(betAmount)
            }
        }, 2500)
    }

    private fun updatePrepUI(snapshot: com.google.firebase.firestore.DocumentSnapshot) {
        val betAmount   = snapshot.getLong("betAmount")?.toInt() ?: 0
        val newPrepTurn = snapshot.getString("prepTurn") ?: "host"
        blindTurn       = snapshot.getString("blindTurn") ?: blindTurn

        if (newPrepTurn != prepTurn) {
            prepTurn     = newPrepTurn
            countDownTimer?.cancel()
            timerRunning = false
        } else {
            prepTurn = newPrepTurn
        }

        if (!prepPhaseReady) return
        updatePrepTurnUI(betAmount)
    }

    private fun updatePrepTurnUI(betAmount: Int) {
        val isMyTurn = (isHost && prepTurn == "host") || (!isHost && prepTurn == "guest")

        if (isMyTurn) {
            countDownTimer?.cancel()
            timerRunning              = true
            textGameStatus.text       = "À toi de préparer !"
            textTimer.visibility      = View.VISIBLE
            buttonValidate.visibility = View.VISIBLE
            buttonValidate.isEnabled  = true
            buttonReveal.visibility   = View.GONE
            buttonSwap.visibility     = View.GONE
            for (i in 0..4) playerCardViews[i]?.isClickable = true
            startTimer(60) { onTimeOut() }
            buttonValidate.setOnClickListener { onValidatePrep() }
        } else {
            countDownTimer?.cancel()
            timerRunning              = false
            textTimer.visibility      = View.GONE
            buttonValidate.visibility = View.GONE
            buttonValidate.isEnabled  = false
            buttonReveal.visibility   = View.GONE
            buttonSwap.visibility     = View.GONE
            for (i in 0..4) playerCardViews[i]?.isClickable = false
            textGameStatus.text = "En attente de l'adversaire..."
        }
    }

    // -------------------------
    // CLICS CARTES
    // -------------------------
    private fun onPlayerCardClick(index: Int) {
        if (currentPhase != "PREP") return
        val isMyTurn = (isHost && prepTurn == "host") || (!isHost && prepTurn == "guest")
        if (!isMyTurn) return

        if (selectedCards.contains(index)) {
            selectedCards.remove(index)
            playerCardViews[index]?.animate()?.translationY(0f)?.setDuration(150)?.start()
        } else {
            selectedCards.add(index)
            playerCardViews[index]?.animate()
                ?.translationY(dpToPx(-44).toFloat())
                ?.setDuration(150)?.start()
        }

        val hasSelection = selectedCards.isNotEmpty()
        buttonReveal.visibility = if (hasSelection) View.VISIBLE else View.GONE
        buttonSwap.visibility   = if (hasSelection && !hasSwapped) View.VISIBLE else View.GONE
    }

    private fun resetCardSelections() {
        for (i in 0..4) playerCardViews[i]?.animate()?.translationY(0f)?.setDuration(150)?.start()
        selectedCards.clear()
    }

    // -------------------------
    // RÉVÉLER
    // -------------------------
    private fun onReveal() {
        if (selectedCards.isEmpty()) return
        for (idx in selectedCards.toList()) {
            if (!localFaceUp[idx]) {
                localFaceUp[idx] = true
                flipCard(playerCardViews[idx]!!, localHand[idx])
            }
            playerCardViews[idx]?.animate()?.translationY(0f)?.setDuration(150)?.start()
        }
        selectedCards.clear()
        buttonReveal.visibility = View.GONE
        buttonSwap.visibility   = View.GONE
    }

    // -------------------------
    // SWAP — cartes séquentielles
    // -------------------------
    private fun onSwap() {
        if (selectedCards.isEmpty() || hasSwapped) return
        val roomDoc = db.collection("rooms").document(roomCode)
        roomDoc.get().addOnSuccessListener { snap ->
            val deck = (snap.get("deck") as? List<*>)?.map { it.toString() }?.toMutableList()
                ?: return@addOnSuccessListener
            if (deck.size < selectedCards.size) {
                textGameStatus.text = "Plus assez de cartes !"; return@addOnSuccessListener
            }

            val newHand        = localHand.toMutableList()
            val newFaceUp      = localFaceUp.toMutableList()
            val swappedIndices = selectedCards.toList().sorted()

            for (idx in swappedIndices) {
                playerCardViews[idx]?.animate()?.translationY(0f)?.setDuration(100)?.start()
            }

            fun sendOne(step: Int) {
                if (step >= swappedIndices.size) {
                    receiveNewCards(swappedIndices, deck, newHand, newFaceUp, roomDoc)
                    return
                }
                val idx      = swappedIndices[step]
                val cardView = playerCardViews[idx]
                if (cardView == null) { sendOne(step + 1); return }

                android.os.Handler(mainLooper).postDelayed({
                    animateCardToDeck(cardView) {
                        cardView.visibility = View.INVISIBLE
                        sendOne(step + 1)
                    }
                }, step * 120L)
            }

            android.os.Handler(mainLooper).postDelayed({ sendOne(0) }, 150)
        }
    }

    private fun receiveNewCards(
        swappedIndices: List<Int>,
        deck: MutableList<String>,
        newHand: MutableList<String>,
        newFaceUp: MutableList<Boolean>,
        roomDoc: com.google.firebase.firestore.DocumentReference
    ) {
        fun receiveOne(step: Int) {
            if (step >= swappedIndices.size) {
                // Finaliser
                localHand   = newHand
                localFaceUp = newFaceUp
                hasSwapped  = true
                selectedCards.clear()
                buttonReveal.visibility = View.GONE
                buttonSwap.visibility   = View.GONE
                val handField    = if (isHost) "hostHand"    else "guestHand"
                val canSwapField = if (isHost) "hostCanSwap" else "guestCanSwap"
                roomDoc.update(mapOf(
                    handField    to newHand,
                    "deck"       to deck,
                    canSwapField to false
                ))
                return
            }

            val idx      = swappedIndices[step]
            val newCard  = deck.removeAt(0)
            newHand[idx]   = newCard
            newFaceUp[idx] = true

            val cardView = playerCardViews[idx]
            if (cardView == null) { receiveOne(step + 1); return }

            cardView.setImageResource(R.drawable.luigi_card_verso)
            cardView.visibility = View.INVISIBLE

            animateCardFromDeck(cardView) {
                cardView.visibility = View.VISIBLE
                flipCard(cardView, newCard)
                android.os.Handler(mainLooper).postDelayed({ receiveOne(step + 1) }, 550)
            }
        }
        receiveOne(0)
    }

    // -------------------------
    // VALIDATION PREP
    // -------------------------
    private fun onValidatePrep() {
        countDownTimer?.cancel(); timerRunning = false
        buttonValidate.visibility = View.GONE
        buttonSwap.visibility     = View.GONE
        buttonReveal.visibility   = View.GONE
        resetCardSelections()
        for (i in 0..4) playerCardViews[i]?.isClickable = false

        val faceUpField = if (isHost) "hostFaceUp" else "guestFaceUp"
        val updates     = mutableMapOf<String, Any?>(faceUpField to localFaceUp)

        // Qui joue en second ? C'est l'opposé du blindTurn (premier joueur)
        val secondTurn = if (blindTurn == "host") "guest" else "host"

        if (prepTurn == secondTurn) {
            // Les deux ont joué → SHOWDOWN
            updates["phase"] = "SHOWDOWN"
            textGameStatus.text = "Showdown !"
        } else {
            // C'est le premier joueur qui vient de valider → passer au second
            updates["prepTurn"] = secondTurn
            textGameStatus.text = "En attente de l'adversaire..."
        }

        db.collection("rooms").document(roomCode).update(updates)
    }

    private fun onTimeOut() {
        timerRunning = false
        val timedOutField = if (isHost) "hostTimedOut" else "guestTimedOut"
        val faceUpField   = if (isHost) "hostFaceUp"   else "guestFaceUp"
        buttonValidate.visibility = View.GONE
        buttonSwap.visibility     = View.GONE
        buttonReveal.visibility   = View.GONE
        for (i in 0..4) playerCardViews[i]?.isClickable = false
        textGameStatus.text = "Temps écoulé !"

        val secondTurn = if (blindTurn == "host") "guest" else "host"
        val updates    = mutableMapOf<String, Any?>(timedOutField to true, faceUpField to localFaceUp)

        if (prepTurn == secondTurn) {
            updates["phase"] = "SHOWDOWN"
        } else {
            updates["prepTurn"] = secondTurn
        }
        db.collection("rooms").document(roomCode).update(updates)
    }

    // -------------------------
    // SHOWDOWN
    // -------------------------
    private fun handleShowdown(snapshot: com.google.firebase.firestore.DocumentSnapshot) {
        seekBarBet.visibility     = View.GONE
        textBetAmount.visibility  = View.GONE
        buttonValidate.visibility = View.GONE
        buttonSwap.visibility     = View.GONE
        buttonReveal.visibility   = View.GONE
        buttonReady.visibility    = View.GONE
        textTimer.visibility      = View.GONE
        textGameStatus.visibility = View.GONE
        deckContainer.visibility  = View.VISIBLE
        hideShowdownResults()

        val hostHand      = (snapshot.get("hostHand")  as? List<*>)?.map { it.toString() } ?: return
        val guestHand     = (snapshot.get("guestHand") as? List<*>)?.map { it.toString() } ?: return
        val hostTimedOut  = snapshot.getBoolean("hostTimedOut")  ?: false
        val guestTimedOut = snapshot.getBoolean("guestTimedOut") ?: false
        val betAmount     = snapshot.getLong("betAmount")?.toInt() ?: 0
        val myHand        = if (isHost) hostHand else guestHand
        val oppHand       = if (isHost) guestHand else hostHand

        for (i in 0..4) {
            playerCardViews[i]?.let  { flipCard(it, myHand[i])  }
            opponentCardViews[i]?.let{ flipCard(it, oppHand[i]) }
        }

        android.os.Handler(mainLooper).postDelayed({
            showShowdownResults(snapshot, hostHand, guestHand, hostTimedOut, guestTimedOut)
            if (isHost) resolveRound(hostHand, guestHand, hostTimedOut, guestTimedOut, betAmount, snapshot)
        }, 700)
    }

    private fun showShowdownResults(
        snapshot: com.google.firebase.firestore.DocumentSnapshot,
        hostHand: List<String>, guestHand: List<String>,
        hostTimedOut: Boolean, guestTimedOut: Boolean
    ) {
        val myHand  = if (isHost) hostHand else guestHand
        val oppHand = if (isHost) guestHand else hostHand
        val myRank  = evaluateHand(myHand)
        val oppRank = evaluateHand(oppHand)

        val iWon = when {
            hostTimedOut && guestTimedOut -> false
            hostTimedOut  -> !isHost
            guestTimedOut -> isHost
            else          -> compareHands(myRank, oppRank, myHand, oppHand) > 0
        }

        val myTimedOut  = if (isHost) hostTimedOut  else guestTimedOut
        val oppTimedOut = if (isHost) guestTimedOut else hostTimedOut

        imagePlayerResult.setImageResource(if (iWon) R.drawable.luigi_result_perfect else R.drawable.luigi_result_toobad)
        imageOpponentResult.setImageResource(if (iWon) R.drawable.luigi_result_toobad else R.drawable.luigi_result_perfect)
        imagePlayerHand.setImageResource(if (myTimedOut)  R.drawable.luigi_result_junk else handRankToDrawable(myRank))
        imageOpponentHand.setImageResource(if (oppTimedOut) R.drawable.luigi_result_junk else handRankToDrawable(oppRank))

        showdownPlayerLayout.alpha        = 0f
        showdownOpponentLayout.alpha      = 0f
        showdownPlayerLayout.visibility   = View.VISIBLE
        showdownOpponentLayout.visibility = View.VISIBLE
        showdownPlayerLayout.animate().alpha(1f).setDuration(400).start()
        showdownOpponentLayout.animate().alpha(1f).setDuration(400).start()

        buttonReady.visibility = View.VISIBLE
        buttonReady.isEnabled  = true
        buttonReady.text       = "➡ Manche suivante"
    }

    private fun hideShowdownResults() {
        showdownPlayerLayout.visibility   = View.GONE
        showdownOpponentLayout.visibility = View.GONE
    }

    private fun updateShowdownUI(snapshot: com.google.firebase.firestore.DocumentSnapshot) {
        val hostReady  = snapshot.getBoolean("hostReady")  ?: false
        val guestReady = snapshot.getBoolean("guestReady") ?: false
        val nextPhase  = snapshot.getString("nextPhase")   ?: "READY"

        if (buttonReady.visibility != View.VISIBLE) {
            buttonReady.visibility = View.VISIBLE
            buttonReady.isEnabled  = true
            buttonReady.text       = "➡ Manche suivante"
            buttonReady.setOnClickListener { onReadyForNextRound(nextPhase) }
        }

        if (hostReady && guestReady && isHost) {
            db.collection("rooms").document(roomCode).update(mapOf(
                "hostReady" to false, "guestReady" to false, "phase" to nextPhase
            ))
        }
    }

    private fun onReadyForNextRound(nextPhase: String) {
        hideShowdownResults()
        textGameStatus.visibility = View.VISIBLE
        buttonReady.isEnabled     = false
        buttonReady.text          = "En attente..."
        val readyField = if (isHost) "hostReady" else "guestReady"
        db.collection("rooms").document(roomCode)
            .update(readyField, true)
            .addOnSuccessListener { checkBothReadyForShowdown(nextPhase) }
    }

    private fun resolveRound(
        hostHand: List<String>, guestHand: List<String>,
        hostTimedOut: Boolean, guestTimedOut: Boolean,
        betAmount: Int,
        snapshot: com.google.firebase.firestore.DocumentSnapshot
    ) {
        val hostCoins   = snapshot.getLong("hostCoins")?.toInt()  ?: 10
        val guestCoins  = snapshot.getLong("guestCoins")?.toInt() ?: 10
        val hostFaceUp  = (snapshot.get("hostFaceUp")  as? List<*>)?.map { it as? Boolean ?: false } ?: List(5) { false }
        val guestFaceUp = (snapshot.get("guestFaceUp") as? List<*>)?.map { it as? Boolean ?: false } ?: List(5) { false }
        val round       = snapshot.getLong("round")?.toInt() ?: 1
        val hostStars   = snapshot.getLong("hostStars")?.toInt()  ?: 0
        val guestStars  = snapshot.getLong("guestStars")?.toInt() ?: 0
        val hostHidden  = hostFaceUp.count  { !it }
        val guestHidden = guestFaceUp.count { !it }

        var newHostCoins  = hostCoins
        var newGuestCoins = guestCoins
        var hostWon = false; var guestWon = false

        when {
            hostTimedOut && guestTimedOut -> {}
            hostTimedOut  -> { newHostCoins  = hostCoins  - betAmount; newGuestCoins = guestCoins + betAmount; guestWon = true }
            guestTimedOut -> { newGuestCoins = guestCoins - betAmount; newHostCoins  = hostCoins  + betAmount; hostWon  = true }
            else -> {
                val hostRank  = evaluateHand(hostHand)
                val guestRank = evaluateHand(guestHand)
                val cmp       = compareHands(hostRank, guestRank, hostHand, guestHand)
                when {
                    cmp > 0 -> {
                        val gain = (betAmount * handMultiplier(hostRank) * hiddenMultiplier(hostHidden)).toInt()
                        newHostCoins = hostCoins + gain; newGuestCoins = guestCoins - betAmount; hostWon = true
                    }
                    cmp < 0 -> {
                        val gain = (betAmount * handMultiplier(guestRank) * hiddenMultiplier(guestHidden)).toInt()
                        newGuestCoins = guestCoins + gain; newHostCoins = hostCoins - betAmount; guestWon = true
                    }
                }
            }
        }

        val newHostStars  = maxOf(0, hostStars  + if (hostWon) 1 else if (guestWon) -1 else 0)
        val newGuestStars = maxOf(0, guestStars + if (guestWon) 1 else if (hostWon) -1 else 0)
        val nextPhase     = if (newHostCoins <= 0 || newGuestCoins <= 0) "ENDED" else "READY"

        db.collection("rooms").document(roomCode).update(mapOf(
            "hostCoins"  to newHostCoins,
            "guestCoins" to newGuestCoins,
            "hostStars"  to newHostStars,
            "guestStars" to newGuestStars,
            "round"      to round + 1,
            "nextPhase"  to nextPhase,
            "hostReady"  to false,
            "guestReady" to false
        ))

        buttonReady.setOnClickListener { onReadyForNextRound(nextPhase) }
    }

    private fun checkBothReadyForShowdown(nextPhase: String) {
        db.collection("rooms").document(roomCode).get().addOnSuccessListener { snap ->
            val hostReady  = snap.getBoolean("hostReady")  ?: false
            val guestReady = snap.getBoolean("guestReady") ?: false
            if (hostReady && guestReady && isHost) {
                db.collection("rooms").document(roomCode).update(mapOf(
                    "hostReady" to false, "guestReady" to false, "phase" to nextPhase
                ))
            }
        }
    }

    // -------------------------
    // FIN DE PARTIE
    // -------------------------
    private fun handleEnded(snapshot: com.google.firebase.firestore.DocumentSnapshot) {
        val hostCoins = snapshot.getLong("hostCoins")?.toInt() ?: 0
        val hostId    = snapshot.getString("hostId") ?: ""
        val iWon      = if (playerId == hostId) hostCoins > 0 else hostCoins <= 0
        AlertDialog.Builder(this)
            .setTitle(if (iWon) "🏆 Victoire !" else "💀 Défaite...")
            .setMessage("Retourner au lobby ?")
            .setPositiveButton("Oui") { _, _ -> finish() }
            .setCancelable(false).show()
    }

    // -------------------------
    // ÉVALUATION MAINS
    // -------------------------
    enum class HandRank { HIGH_CARD, PAIR, TWO_PAIR, THREE_KIND, FULL_HOUSE, FOUR_KIND, FIVE_KIND }

    private fun handRankToDrawable(rank: HandRank): Int = when (rank) {
        HandRank.FIVE_KIND  -> R.drawable.luigi_result_5ofakind
        HandRank.FOUR_KIND  -> R.drawable.luigi_result_4ofakind
        HandRank.FULL_HOUSE -> R.drawable.luigi_result_fullhouse
        HandRank.THREE_KIND -> R.drawable.luigi_result_3ofakind
        HandRank.TWO_PAIR   -> R.drawable.luigi_result_2pairs
        HandRank.PAIR       -> R.drawable.luigi_result_1pair
        HandRank.HIGH_CARD  -> R.drawable.luigi_result_junk
    }

    private fun evaluateHand(hand: List<String>): HandRank {
        val counts = hand.groupBy { it }.mapValues { it.value.size }
        val sorted = counts.values.sortedDescending()
        return when {
            sorted[0] == 5 -> HandRank.FIVE_KIND
            sorted[0] == 4 -> HandRank.FOUR_KIND
            sorted[0] == 3 && sorted.size > 1 && sorted[1] == 2 -> HandRank.FULL_HOUSE
            sorted[0] == 3 -> HandRank.THREE_KIND
            sorted[0] == 2 && sorted.size > 1 && sorted[1] == 2 -> HandRank.TWO_PAIR
            sorted[0] == 2 -> HandRank.PAIR
            else           -> HandRank.HIGH_CARD
        }
    }

    private fun handMultiplier(rank: HandRank): Double = when (rank) {
        HandRank.FIVE_KIND  -> 16.0
        HandRank.FOUR_KIND  -> 8.0
        HandRank.FULL_HOUSE -> 6.0
        HandRank.THREE_KIND -> 4.0
        HandRank.TWO_PAIR   -> 3.0
        HandRank.PAIR       -> 2.0
        HandRank.HIGH_CARD  -> 1.0
    }

    private fun hiddenMultiplier(hiddenCount: Int): Double = when (hiddenCount) {
        1 -> 1.25; 2 -> 1.5; 3 -> 1.75; 4 -> 2.0; 5 -> 3.0; else -> 1.0
    }

    private fun compareHands(rank1: HandRank, rank2: HandRank, hand1: List<String>, hand2: List<String>): Int {
        if (rank1.ordinal != rank2.ordinal) return rank1.ordinal - rank2.ordinal
        val c1 = hand1.groupBy { it }.mapValues { it.value.size }
        val c2 = hand2.groupBy { it }.mapValues { it.value.size }
        val s1 = c1.entries.sortedWith(compareByDescending<Map.Entry<String,Int>> { it.value }.thenByDescending { SYMBOL_STRENGTH[it.key] ?: 0 })
        val s2 = c2.entries.sortedWith(compareByDescending<Map.Entry<String,Int>> { it.value }.thenByDescending { SYMBOL_STRENGTH[it.key] ?: 0 })
        for (i in s1.indices) {
            val a = SYMBOL_STRENGTH[s1[i].key] ?: 0
            val b = SYMBOL_STRENGTH[s2[i].key] ?: 0
            if (a != b) return a - b
        }
        return 0
    }

    // -------------------------
    // UI HELPERS
    // -------------------------
    private fun showPlayerCards() {
        for (i in 0..4) {
            playerCardViews[i]?.apply {
                setImageResource(R.drawable.luigi_card_verso)
                visibility = View.VISIBLE; translationY = 0f; scaleX = 1f; scaleY = 1f
            }
            opponentCardViews[i]?.apply {
                setImageResource(R.drawable.luigi_card_verso); visibility = View.VISIBLE
            }
        }
    }

    private fun hideAllCards() {
        for (i in 0..4) {
            playerCardViews[i]?.visibility   = View.INVISIBLE
            opponentCardViews[i]?.visibility = View.INVISIBLE
        }
    }

    private fun flipCard(imageView: ImageView, symbol: String) {
        val versoReturn  = R.drawable.luigi_card_verso_return
        val symbolReturn = SYMBOL_TO_RETURN_DRAWABLE[symbol] ?: versoReturn
        val symbolFinal  = SYMBOL_TO_DRAWABLE[symbol] ?: R.drawable.luigi_card_verso
        imageView.animate().scaleX(0f).setDuration(120).withEndAction {
            imageView.setImageResource(versoReturn)
            imageView.layoutParams.width = dpToPx(CARD_W / 2); imageView.requestLayout()
            imageView.animate().scaleX(1f).setDuration(120).withEndAction {
                imageView.animate().scaleX(0f).setDuration(120).withEndAction {
                    imageView.setImageResource(symbolReturn)
                    imageView.layoutParams.width = dpToPx(CARD_W / 2); imageView.requestLayout()
                    imageView.animate().scaleX(1f).setDuration(120).withEndAction {
                        imageView.setImageResource(symbolFinal)
                        imageView.layoutParams.width = dpToPx(CARD_W); imageView.requestLayout()
                    }.start()
                }.start()
            }.start()
        }.start()
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    private fun startTimer(seconds: Int, onFinish: () -> Unit) {
        countDownTimer?.cancel()
        textTimer.visibility = View.VISIBLE
        countDownTimer = object : CountDownTimer(seconds * 1000L, 1000L) {
            override fun onTick(ms: Long) { textTimer.text = "⏱ ${ms / 1000}s" }
            override fun onFinish() { textTimer.text = "⏱ 0s"; onFinish() }
        }.start()
    }

    override fun onDestroy() {
        super.onDestroy()
        countDownTimer?.cancel()
        gameListener?.remove()
    }
}