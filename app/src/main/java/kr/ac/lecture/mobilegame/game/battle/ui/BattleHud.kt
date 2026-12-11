package kr.ac.lecture.mobilegame.game.battle.ui

import kr.ac.lecture.mobilegame.game.battle.combat.BattleResult
import kr.ac.lecture.mobilegame.game.battle.combat.BattleUiSnapshot
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.data.UnitStats

/** 전투 중 버튼을 눌렀을 때 할 일. Activity가 GL 스레드로 넘겨 처리합니다. */
interface BattleHudActions {
    fun onPauseButton()
    fun onSummon(slot: Int)
    fun onUpgradePot()
    fun onShout()
}

/**
 * 전장 위에 겹치는 위 · 아래 막대입니다. 위: 일시정지 · 스테이지 이름 · 보스·연장전 알림 · 엽전, 아래: 엽전 항아리 · 소환 버튼 · 장승 호통.
 * [show]는 지난 값과 달라진 칸만 고칩니다.
 */
class BattleHud(private val context: Context, stageTitle: String, deck: List<UnitStats>, private val actions: BattleHudActions) {
    private val moneyLabel = BattleUi.shadowed(BattleUi.label(context, 20f, BattleUi.GOLD, bold = true))
    private val bossLabel = BattleUi.shadowed(BattleUi.label(context, 16f, Color.rgb(255, 110, 90), bold = true, context.getString(R.string.battle_boss))).apply {
        gravity = Gravity.CENTER
        visibility = View.INVISIBLE
    }
    private val potText = BattleUi.label(context, 11f, Color.WHITE, bold = true).apply { gravity = Gravity.CENTER }
    private val shoutText = BattleUi.label(context, 11f, Color.WHITE, bold = true).apply { gravity = Gravity.CENTER }
    /** 왼쪽 아래 엽전 항아리 버튼: 항아리 그림 + 레벨·올리는 엽전 */
    private val potButton = iconButton("icon_pot", potText, Color.argb(230, 150, 105, 30)) { actions.onUpgradePot() }
    /** 오른쪽 아래 호통 버튼: 소리치는 장승 그림 + 충전률. 준비되면 숨 쉬듯 커졌다 작아집니다. */
    private val shoutButton = iconButton("base_jangseung_shout", shoutText, Color.argb(230, 120, 60, 40)) { actions.onShout() }
    private val shoutPulse = android.animation.ObjectAnimator.ofPropertyValuesHolder(
        shoutButton,
        android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.08f),
        android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.08f),
    ).apply {
        duration = 450
        repeatCount = android.animation.ValueAnimator.INFINITE
        repeatMode = android.animation.ValueAnimator.REVERSE
    }
    private val slots = deck.mapIndexed { index, stats -> SummonSlotView(context, stats.look.image) { actions.onSummon(index) } }
    private var last: BattleUiSnapshot? = null

    val topBar: View = BattleUi.row(context).apply {
        addView(BattleUi.button(context, context.getString(R.string.battle_pause), Color.argb(200, 40, 30, 50), 16f) { actions.onPauseButton() }.apply {
            setPadding(0, 0, 0, 0)
            background = BattleUi.buttonBackground(context, Color.argb(200, 40, 30, 50), radiusDp = 22)
        }, LinearLayout.LayoutParams(context.dp(44), context.dp(44)))
        addView(BattleUi.label(context, 15f, Color.WHITE, bold = true, stageTitle).apply {
            setPadding(context.dp(12), context.dp(4), context.dp(12), context.dp(4))
            background = BattleUi.rounded(context, Color.argb(170, 20, 14, 12), 14)
        }, BattleUi.wrap().apply { leftMargin = context.dp(8) })
        addView(bossLabel, BattleUi.weighted())
        addView(BattleUi.withIcon(moneyLabel, R.drawable.icon_coin, 28).apply {
            setPadding(context.dp(10), context.dp(2), context.dp(14), context.dp(2))
            background = BattleUi.rounded(context, Color.argb(190, 20, 14, 12), 18, BattleUi.GOLD, 1)
        }, BattleUi.wrap())
    }

    val bottomBar: View = BattleUi.row(context, Gravity.BOTTOM).apply {
        addView(potButton, LinearLayout.LayoutParams(context.dp(90), context.dp(76)))
        val slotRow = BattleUi.row(context)
        slots.forEach { slotRow.addView(it, LinearLayout.LayoutParams(context.dp(62), context.dp(70)).apply { setMargins(context.dp(3), 0, context.dp(3), 0) }) }
        val scroller = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            addView(slotRow)
        }
        addView(BattleUi.row(context, Gravity.CENTER).apply { addView(scroller) }, LinearLayout.LayoutParams(0, -2, 1f))
        addView(shoutButton, LinearLayout.LayoutParams(context.dp(90), context.dp(76)))
    }

    private fun iconButton(icon: String, text: View, color: Int, onClick: () -> Unit) = BattleUi.column(context).apply {
        gravity = Gravity.CENTER
        background = BattleUi.buttonBackground(context, color)
        setPadding(context.dp(2), context.dp(3), context.dp(2), context.dp(3))
        addView(BattleUi.namedImage(context, icon), LinearLayout.LayoutParams(context.dp(40), context.dp(36)))
        addView(text, BattleUi.wrap())
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
    }

    fun show(snapshot: BattleUiSnapshot) {
        val old = last
        last = snapshot
        if (old?.money != snapshot.money || old.moneyMax != snapshot.moneyMax) {
            moneyLabel.text = context.getString(R.string.battle_money, snapshot.money, snapshot.moneyMax)
        }
        snapshot.slots.forEachIndexed { i, slot -> slots.getOrNull(i)?.show(slot) }
        if (old?.potLevel != snapshot.potLevel || old.potUpgradeCost != snapshot.potUpgradeCost) {
            potText.text = snapshot.potUpgradeCost?.let { context.getString(R.string.battle_pot, snapshot.potLevel, it) }
                ?: context.getString(R.string.battle_pot_max, snapshot.potLevel)
        }
        setEnabledLook(potButton, snapshot.potReady)
        if (old?.shoutPercent != snapshot.shoutPercent) shoutText.setShoutText(snapshot.shoutPercent)
        val playing = snapshot.result == BattleResult.PLAYING
        val shoutReady = playing && snapshot.shoutPercent >= 100
        setEnabledLook(shoutButton, shoutReady)
        if (shoutReady && !shoutPulse.isStarted) shoutPulse.start()
        if (!shoutReady && shoutPulse.isStarted) {
            shoutPulse.cancel()
            shoutButton.scaleX = 1f
            shoutButton.scaleY = 1f
        }
        // 연장전 알림이 보스 알림보다 먼저입니다(같은 자리를 씁니다).
        if (old?.overtime != snapshot.overtime) bossLabel.setText(if (snapshot.overtime) R.string.battle_overtime else R.string.battle_boss)
        bossLabel.visibility = if ((snapshot.bossAppeared || snapshot.overtime) && playing) View.VISIBLE else View.INVISIBLE
    }

    private fun setEnabledLook(view: View, enabled: Boolean) {
        view.isEnabled = enabled
        // 묶음 View는 자식이 흐려지지 않으므로 그림·글자도 같이 흐리게 합니다.
        (view as LinearLayout).let { for (i in 0 until it.childCount) it.getChildAt(i).alpha = if (enabled) 1f else 0.55f }
    }

    /** 화면을 떠날 때 반복 연출을 멈춥니다. */
    fun release() = shoutPulse.cancel()

    private fun TextView.setShoutText(percent: Int) {
        text = if (percent >= 100) context.getString(R.string.battle_shout_ready) else context.getString(R.string.battle_shout_charging, percent)
    }
}
