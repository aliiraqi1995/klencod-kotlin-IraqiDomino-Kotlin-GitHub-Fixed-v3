package com.alialanbaki.iraqidomino

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.alialanbaki.iraqidomino.ai.DominoBotAi
import com.alialanbaki.iraqidomino.engine.DominoEngine
import com.alialanbaki.iraqidomino.model.BotDifficulty
import com.alialanbaki.iraqidomino.model.GameMode
import com.alialanbaki.iraqidomino.model.RoundResult
import com.alialanbaki.iraqidomino.net.LanRoomManager

class MainActivity : AppCompatActivity() {

    private lateinit var menuLayout: LinearLayout
    private lateinit var gameLayout: LinearLayout
    private lateinit var difficultySpinner: Spinner
    private lateinit var tvScore: TextView
    private lateinit var tvTurnInfo: TextView
    private lateinit var tvBoardChain: TextView
    private lateinit var handContainer: LinearLayout
    private lateinit var btnPassOrDraw: Button

    private var engine: DominoEngine? = null
    private var botAi = DominoBotAi(BotDifficulty.MEDIUM)
    private var soundEnabled = true
    private var lanManager: LanRoomManager? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        menuLayout = findViewById(R.id.menuLayout)
        gameLayout = findViewById(R.id.gameLayout)
        difficultySpinner = findViewById(R.id.difficultySpinner)
        tvScore = findViewById(R.id.tvScore)
        tvTurnInfo = findViewById(R.id.tvTurnInfo)
        tvBoardChain = findViewById(R.id.tvBoardChain)
        handContainer = findViewById(R.id.handContainer)
        btnPassOrDraw = findViewById(R.id.btnPassOrDraw)

        difficultySpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            listOf("سهل", "متوسط", "صعب")
        )

        findViewById<Button>(R.id.btnVsAi).setOnClickListener { startGame(GameMode.DUO_VS_AI) }
        findViewById<Button>(R.id.btnTwoLocal).setOnClickListener { startGame(GameMode.TWO_LOCAL) }
        findViewById<Button>(R.id.btnQuadAi).setOnClickListener { startGame(GameMode.QUAD_VS_AI) }

        findViewById<Button>(R.id.btnLan).setOnClickListener {
            lanManager = LanRoomManager()
            lanManager?.startHost { _, _ -> }
            Toast.makeText(this, "تم فتح غرفة LAN (نقص اللاعبين يكمله الجهاز)", Toast.LENGTH_SHORT).show()
            startGame(GameMode.QUAD_LAN)
        }

        findViewById<Button>(R.id.btnSettings).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(R.string.settings)
                .setMessage("الصوت مفعل حالياً. يمكنك تبديله.")
                .setPositiveButton(if (soundEnabled) "إيقاف الصوت" else "تشغيل الصوت") { _, _ ->
                    soundEnabled = !soundEnabled
                }
                .setNegativeButton("إغلاق", null)
                .show()
        }

        findViewById<Button>(R.id.btnAbout).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(R.string.about_dev)
                .setMessage(R.string.dev_info)
                .setPositiveButton("حسناً", null)
                .show()
        }

        findViewById<Button>(R.id.btnExit).setOnClickListener {
            lanManager?.stop()
            finishAffinity()
        }

        findViewById<Button>(R.id.btnBackMenu).setOnClickListener {
            gameLayout.visibility = View.GONE
            menuLayout.visibility = View.VISIBLE
        }

        btnPassOrDraw.setOnClickListener {
            val eng = engine ?: return@setOnClickListener
            val current = eng.players[eng.currentTurn]
            if (!current.isHuman) return@setOnClickListener
            val result = eng.passOrDraw(current.index)
            handleRoundEndOrContinue(eng, result)
        }
    }

    private fun selectedDifficulty(): BotDifficulty = when (difficultySpinner.selectedItemPosition) {
        0 -> BotDifficulty.EASY
        2 -> BotDifficulty.HARD
        else -> BotDifficulty.MEDIUM
    }

    private fun startGame(mode: GameMode) {
        botAi = DominoBotAi(selectedDifficulty())
        val eng = DominoEngine(mode)
        eng.setupPlayers()
        eng.startNewRound()
        engine = eng

        menuLayout.visibility = View.GONE
        gameLayout.visibility = View.VISIBLE
        runBotsIfNeeded(eng)
        renderGame(eng)
    }

    private fun runBotsIfNeeded(eng: DominoEngine) {
        var safety = 0
        while (safety++ < 60) {
            val player = eng.players[eng.currentTurn]
            if (player.isHuman) break
            val legal = eng.legalMovesFor(player.index)
            val chosen = botAi.chooseMove(
                seatIndex = player.index,
                team = player.team,
                isTeamMode = eng.players.size == 4,
                hand = player.hand,
                leftEnd = eng.leftEnd,
                rightEnd = eng.rightEnd,
                playedTiles = eng.board,
                passedBySeat = eng.passedBySeat,
                legalMoves = legal
            )
            val result = if (chosen != null) eng.playMove(player.index, chosen) else eng.passOrDraw(player.index)
            if (result != null) {
                showResultDialog(eng, result)
                return
            }
        }
    }

    private fun handleRoundEndOrContinue(eng: DominoEngine, result: RoundResult?) {
        if (result != null) {
            showResultDialog(eng, result)
            return
        }
        runBotsIfNeeded(eng)
        renderGame(eng)
    }

    private fun showResultDialog(eng: DominoEngine, result: RoundResult) {
        renderGame(eng)
        AlertDialog.Builder(this)
            .setTitle("نهاية الجولة")
            .setMessage("${result.message}\nالنتيجة: A=${eng.scoreA} | B=${eng.scoreB}")
            .setPositiveButton("جولة جديدة") { _, _ ->
                eng.startNewRound()
                runBotsIfNeeded(eng)
                renderGame(eng)
            }
            .setNegativeButton("القائمة") { _, _ ->
                gameLayout.visibility = View.GONE
                menuLayout.visibility = View.VISIBLE
            }
            .setCancelable(false)
            .show()
    }

    private fun renderGame(eng: DominoEngine) {
        tvScore.text = "فريق A: ${eng.scoreA} | فريق B: ${eng.scoreB}"
        val active = eng.players[eng.currentTurn]
        tvTurnInfo.text = "الدور: ${active.name} (فريق ${active.team.name})"
        tvBoardChain.text = if (eng.board.isEmpty()) {
            "الطاولة فارغة"
        } else {
            eng.board.joinToString("  ") { it.label() }
        }

        btnPassOrDraw.text = if (eng.mode == GameMode.DUO_VS_AI && eng.boneyard.isNotEmpty()) {
            "سحب (${eng.boneyard.size})"
        } else {
            "باس"
        }

        handContainer.removeAllViews()
        val legal = eng.legalMovesFor(active.index)
        active.hand.forEach { tile ->
            val btn = Button(this).apply {
                text = tile.label()
                setBackgroundResource(R.drawable.bg_tile)
                setTextColor(0xFF0F3D2E.toInt())
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                lp.setMargins(8, 0, 8, 0)
                layoutParams = lp
                setOnClickListener {
                    if (!active.isHuman) return@setOnClickListener
                    val move = legal.firstOrNull { it.tile == tile }
                    if (move == null) {
                        Toast.makeText(context, "هذا الحجر لا يطابق الأطراف", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                    val result = eng.playMove(active.index, move)
                    handleRoundEndOrContinue(eng, result)
                }
            }
            handContainer.addView(btn)
        }
    }

    override fun onDestroy() {
        lanManager?.stop()
        super.onDestroy()
    }
}