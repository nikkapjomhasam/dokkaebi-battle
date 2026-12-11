package kr.ac.lecture.mobilegame.game.battle.ui

import kr.ac.lecture.mobilegame.game.battle.combat.Battle
import kr.ac.lecture.mobilegame.game.battle.combat.BattleResult
import kr.ac.lecture.mobilegame.game.battle.combat.BattleUiSnapshot
import kr.ac.lecture.mobilegame.game.battle.world.BattleEvent
import kr.ac.lecture.mobilegame.ScreenSetup
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.window.OnBackInvokedDispatcher
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.foundation.core.SceneSurfaceView
import kr.ac.lecture.mobilegame.game.battle.BattleScene
import kr.ac.lecture.mobilegame.game.battle.audio.GameAudio
import kr.ac.lecture.mobilegame.game.battle.audio.Music
import kr.ac.lecture.mobilegame.game.battle.audio.Sfx
import kr.ac.lecture.mobilegame.game.battle.data.BattleData
import kr.ac.lecture.mobilegame.game.battle.data.BattleRepository
import kr.ac.lecture.mobilegame.game.battle.render.BattlePainter
import kr.ac.lecture.mobilegame.game.battle.render.BattleSprites
import kr.ac.lecture.mobilegame.game.battle.render.UnitEffects
import kr.ac.lecture.mobilegame.game.battle.rules.PlayerProgress
import kr.ac.lecture.mobilegame.game.battle.rules.ProgressRules
import kr.ac.lecture.mobilegame.game.battle.rules.ProgressStore
import kr.ac.lecture.mobilegame.game.battle.rules.VictoryReward
import kr.ac.lecture.mobilegame.game.battle.ui.BattlePanel.Action
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * 한 스테이지 전투 화면. 판 만들기 · 승패 처리 · 보상 저장 · 일시정지 흐름만 맡습니다.
 * 전장 그리기는 [BattlePainter], 위아래 막대는 [BattleHud], 가운데 창은 [BattlePanel]이 합니다.
 * 전투 계산은 GL 스레드에서 하므로 버튼 입력은 [SceneSurfaceView.runOnGameThread]로 넘깁니다.
 */
class BattleActivity : Activity(), BattleHudActions {
    private lateinit var data: BattleData
    private lateinit var rules: ProgressRules
    private lateinit var store: ProgressStore
    private lateinit var progress: PlayerProgress
    private lateinit var stageId: String
    private lateinit var battle: Battle
    private lateinit var gameView: SceneSurfaceView
    private lateinit var hud: BattleHud
    private lateinit var panel: BattlePanel
    private lateinit var backdrop: BattleBackdrop
    /** GL 스레드에서 만들어지므로 그 전에는 null입니다. 전장 끌기에만 씁니다. */
    @Volatile
    private var painter: BattlePainter? = null
    private var lastTouchX = 0f
    private val pinch by lazy {
        ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val factor = detector.scaleFactor
                val focusX = detector.focusX
                gameView.runOnGameThread { painter?.zoomBy(factor, focusX) }
                return true
            }
        })
    }

    @Volatile
    private var paused = false
    /** 결과 창을 이미 띄웠으면 true. 다시 하기를 누르면 false로 돌아갑니다. */
    private var resultShown = false
    /** 다시 하기를 누른 뒤 GL 스레드가 새 판을 시작하기 전까지 들어오는 지난 판 결과를 무시합니다. */
    private var waitingRestart = false
    // GL 스레드가 보낸 최신 값만 남겨, UI 스레드에 일이 쌓이지 않게 합니다.
    private val pendingUi = AtomicReference<BattleUiSnapshot?>(null)
    /** 이번 판에서 쓰러뜨린 적 수(미션 기록용) */
    private val kills = AtomicInteger(0)
    private val applyUi = Runnable { pendingUi.getAndSet(null)?.let(::showStatus) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        data = BattleRepository.data(this)
        rules = ProgressRules(data)
        store = ProgressStore(this, rules)
        progress = store.load()
        stageId = intent.getStringExtra(EXTRA_STAGE) ?: data.stages.first().id
        if (data.stages.none { it.id == stageId } || !rules.isStageOpen(progress, stageId)) {
            finish()
            return
        }
        battle = Battle(rules.setup(progress, stageId))
        GameAudio.init(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // 화면 전체를 쓰고(비율 차이는 BattlePainter가 배경으로 채움), 그림을 줄여 보여 주므로 부드러운 필터를 씁니다.
        gameView = SceneSurfaceView(this, contentAspectRatio = null, nearestFiltering = false) { resources ->
            val sprites = BattleSprites(resources) { BattleRepository.drawableId(this, it) }
            val setup = battle.setup
            val looks = setup.deck.map { it.look } + setup.stage.waves.map { data.enemy(it.enemyId).look }
            sprites.preload(setup.stage.zoneId, looks.map { it.motion.id }.distinct())
            if (setup.deck.any { it.id in UnitEffects.UNIT_IDS }) sprites.preloadEffects()
            val battlePainter = BattlePainter(sprites).also { painter = it }
            BattleScene(battle, battlePainter, isPaused = { paused }, onEvent = ::onBattleEvent) { snapshot ->
                if (pendingUi.getAndSet(snapshot) == null) runOnUiThread(applyUi)
            }
        }
        val stage = data.stage(stageId)
        hud = BattleHud(this, getString(R.string.battle_stage_title, stage.id, stage.name), battle.setup.deck, this)
        panel = BattlePanel(this)
        setContentView(buildContentView())
        ScreenSetup.hideSystemBars(this)
        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { onBack() }
        }
    }

    @SuppressLint("ClickableViewAccessibility") // 전장 끌기만 하고 클릭 동작은 없습니다.
    private fun buildContentView(): FrameLayout {
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        root.addView(gameView, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        gameView.setOnTouchListener { _, event -> onFieldTouch(event) }
        val overlay = FrameLayout(this).apply { setPadding(dp(10), dp(6), dp(10), dp(8)) }
        backdrop = BattleBackdrop(this, gameView, overlay)
        overlay.addView(hud.topBar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        overlay.addView(hud.bottomBar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        ScreenSetup.applyInsets(overlay)
        root.addView(overlay, FrameLayout.LayoutParams(-1, -1))
        root.addView(backdrop.view, FrameLayout.LayoutParams(-1, -1))
        val panelLayer = FrameLayout(this)
        panelLayer.addView(panel.view, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        ScreenSetup.applyInsets(panelLayer)
        root.addView(panelLayer, FrameLayout.LayoutParams(-1, -1))
        return root
    }

    /** 버튼이 없는 빈 곳에서 한 손가락으로 끌면 전장을 좌우로 옮기고, 두 손가락을 벌리거나 오므리면 확대·축소합니다. */
    private fun onFieldTouch(event: MotionEvent): Boolean {
        pinch.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> lastTouchX = event.x
            MotionEvent.ACTION_MOVE -> if (event.pointerCount == 1) {
                val dx = event.x - lastTouchX
                lastTouchX = event.x
                gameView.runOnGameThread { painter?.panByPixels(dx) }
            }
            // 손가락 하나를 떼면 남은 손가락 위치부터 다시 끌기를 셉니다.
            MotionEvent.ACTION_POINTER_UP -> lastTouchX = event.getX(if (event.actionIndex == 0) 1 else 0)
        }
        return true
    }

    /** GL 스레드에서 불립니다. GameAudio는 어느 스레드에서 불러도 됩니다. */
    /** GL 스레드에서 불립니다. 쓰러뜨린 적 수를 세고 소리를 냅니다. */
    private fun onBattleEvent(event: BattleEvent) {
        if (event == BattleEvent.ENEMY_DOWN) kills.incrementAndGet()
        playSound(event)
    }

    private fun playSound(event: BattleEvent) = GameAudio.play(
        when (event) {
            BattleEvent.SUMMON -> Sfx.SUMMON
            BattleEvent.HIT -> Sfx.HIT
            BattleEvent.HIT_BIG -> Sfx.HIT_BIG
            BattleEvent.ENEMY_DOWN -> Sfx.ENEMY_DOWN
            BattleEvent.BOSS, BattleEvent.OVERTIME -> Sfx.BOSS
            BattleEvent.SHOUT -> Sfx.SHOUT
            BattleEvent.POT_UP -> Sfx.POT
        },
    )

    override fun onPauseButton() = showPause()
    override fun onSummon(slot: Int) = gameView.runOnGameThread { battle.summon(slot) }
    override fun onUpgradePot() = gameView.runOnGameThread { battle.upgradePot() }
    override fun onShout() = gameView.runOnGameThread { battle.shout() }

    private fun showStatus(snapshot: BattleUiSnapshot) {
        if (isFinishing || isDestroyed) return
        hud.show(snapshot)
        if (snapshot.result == BattleResult.PLAYING) {
            waitingRestart = false
        } else if (!resultShown && !waitingRestart) {
            resultShown = true
            val victory = snapshot.result == BattleResult.VICTORY
            GameAudio.music(if (victory) Music.VICTORY else Music.DEFEAT)
            if (victory) onVictory() else onDefeat()
        }
    }

    private fun onVictory() {
        val (next, reward) = rules.applyVictory(progress, stageId, kills.getAndSet(0))
        progress = next
        store.save(next)
        val actions = listOfNotNull(
            nextStageId()?.let { id -> Action(getString(R.string.battle_next_stage)) { openStage(id) } },
            Action(getString(R.string.battle_to_hub), BattlePanel.SECONDARY) { finish() },
        )
        showPanel(getString(R.string.battle_victory), rewardText(reward), actions, image = "result_victory", extra = newUnitCards(reward))
    }

    private fun onDefeat() {
        progress = rules.addKills(progress, kills.getAndSet(0))
        store.save(progress)
        showDefeat()
    }

    private fun showDefeat() = showPanel(
        getString(R.string.battle_defeat),
        getString(R.string.battle_defeat_hint),
        listOf(
            Action(getString(R.string.battle_retry)) { restart() },
            Action(getString(R.string.battle_to_hub), BattlePanel.SECONDARY) { finish() },
        ),
        image = "result_defeat",
    )

    private fun showPause() {
        if (resultShown) return
        paused = true
        showPanel(
            getString(R.string.battle_paused), null,
            listOf(
                Action(getString(R.string.battle_resume)) { resume() },
                Action(getString(R.string.battle_retry), BattlePanel.WARNING) { restart() },
                Action(getString(R.string.battle_to_hub), BattlePanel.SECONDARY) { finish() },
            ),
        )
    }

    private fun rewardText(reward: VictoryReward): String = buildList {
        add(getString(R.string.reward_xp, reward.xp))
        if (reward.buckwheat > 0) add(getString(R.string.reward_buckwheat, reward.buckwheat))
    }.joinToString("\n")

    /** 이번 승리로 합류한 도깨비를 그림과 이름으로 보여 주는 칸. 없으면 null */
    private fun newUnitCards(reward: VictoryReward): View? {
        if (reward.newUnits.isEmpty()) return null
        val cards = BattleUi.column(this)
        reward.newUnits.forEach { ally ->
            val form = ally.forms.first()
            val card = BattleUi.row(this).apply {
                setPadding(dp(10), dp(8), dp(18), dp(8))
                background = BattleUi.rounded(context, Color.argb(235, 255, 250, 236), 12, BattleUi.GOLD, 3)
            }
            card.addView(BattleUi.unitImage(this, form.look.image), LinearLayout.LayoutParams(dp(64), dp(64)).apply { rightMargin = dp(12) })
            val text = BattleUi.column(this)
            text.addView(BattleUi.label(this, 13f, BattleUi.RED, bold = true, getString(R.string.reward_new_unit)), BattleUi.wrap())
            text.addView(BattleUi.label(this, 20f, BattleUi.INK, bold = true, form.name), BattleUi.wrap())
            card.addView(text, BattleUi.wrap())
            card.scaleX = 0.6f
            card.scaleY = 0.6f
            card.alpha = 0f
            card.animate().scaleX(1f).scaleY(1f).alpha(1f).setStartDelay(350).setDuration(380).setInterpolator(OvershootInterpolator(2.2f)).start()
            cards.addView(card, BattleUi.wrap().apply { topMargin = dp(4); gravity = Gravity.CENTER_HORIZONTAL })
        }
        return cards
    }

    private fun nextStageId(): String? {
        val index = data.stages.indexOfFirst { it.id == stageId }
        return data.stages.getOrNull(index + 1)?.id?.takeIf { rules.isStageOpen(progress, it) }
    }

    private fun openStage(id: String) {
        startActivity(intent(this, id))
        finish()
    }

    /** 뒤 화면을 흐리게 깐 다음 가운데 창을 띄웁니다. */
    private fun showPanel(title: String, body: String?, actions: List<Action>, image: String? = null, extra: View? = null) {
        backdrop.show { panel.show(title, body, actions, image, extra) }
    }

    private fun hidePanel() {
        backdrop.hide()
        panel.hide()
    }

    private fun resume() {
        hidePanel()
        paused = false
    }

    private fun restart() {
        hidePanel()
        resultShown = false
        waitingRestart = true
        kills.set(0)
        gameView.runOnGameThread { battle.restart() }
        paused = false
        GameAudio.music(Music.BATTLE)
    }

    private fun onBack() {
        when {
            resultShown -> finish()
            paused -> resume()
            else -> showPause()
        }
    }

    // API 33 이상은 onCreate에서 등록한 OnBackInvokedCallback이 받고, 이 함수는 그보다 낮은 기기에서만 불립니다.
    @Deprecated("API 33 미만에서만 불립니다.")
    @SuppressLint("GestureBackNavigation")
    override fun onBackPressed() = onBack()

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) ScreenSetup.hideSystemBars(this)
    }

    override fun onResume() {
        super.onResume()
        if (::gameView.isInitialized) gameView.onHostResume()
        // 결과 창이 떠 있으면 승리·패배 곡을 다시 틀지 않습니다.
        if (!resultShown) GameAudio.music(Music.BATTLE)
    }

    override fun onDestroy() {
        if (::hud.isInitialized) hud.release()
        super.onDestroy()
    }

    override fun onPause() {
        // 앱을 잠시 나갔다 오면 일시정지 창부터 보여 줍니다.
        if (::gameView.isInitialized) {
            if (!resultShown && !paused) showPause()
            gameView.onHostPause()
        }
        GameAudio.pauseMusic()
        super.onPause()
    }

    companion object {
        private const val EXTRA_STAGE = "stage"

        fun intent(context: Context, stageId: String): Intent = Intent(context, BattleActivity::class.java).putExtra(EXTRA_STAGE, stageId)
    }
}
