package kr.ac.lecture.mobilegame.game.battle.ui.hub

import android.animation.Animator
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.audio.GameAudio
import kr.ac.lecture.mobilegame.game.battle.audio.Sfx
import kr.ac.lecture.mobilegame.game.battle.data.BattleRepository
import kr.ac.lecture.mobilegame.game.battle.ui.BattleUi

/**
 * 홈 화면: 위쪽 재화, 오른쪽 큰 「출격」 버튼과 아래 화면 버튼들.
 * 출격 버튼의 맥박 연출은 여기서 만들고 [stopAnimations]·[pauseAnimations]로 멈춥니다.
 */
internal class HomeScreen(private val activity: Activity) {
    private val animators = mutableListOf<Animator>()

    /** stageTab은 큰 출격 버튼, menuTabs는 그 아래 작은 버튼들에 연결합니다. */
    fun build(topBar: View, stageTab: HubTab, menuTabs: List<HubTab>, hasNews: (HubTab) -> Boolean, debugTools: View?, open: (HubTab) -> Unit): View = with(activity) {
        val home = FrameLayout(this)
        home.addView(image("home_bg").apply { scaleType = ImageView.ScaleType.CENTER_CROP }, FrameLayout.LayoutParams(-1, -1))
        home.addView(image("base_jangseung").apply { adjustViewBounds = true }, FrameLayout.LayoutParams(-2, dp(250), Gravity.BOTTOM or Gravity.START).apply { setMargins(dp(24), 0, 0, dp(20)) })
        BattleUi.unitImage(this, "kkoma_1").let { home.addView(it.apply { adjustViewBounds = true }, FrameLayout.LayoutParams(-2, dp(120), Gravity.BOTTOM or Gravity.START).apply { setMargins(dp(200), 0, 0, dp(28)) }) }

        home.addView(topBar, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))

        val menu = BattleUi.column(this).apply { gravity = Gravity.CENTER_HORIZONTAL }
        val battle = BattleUi.button(this, getString(R.string.hub_battle_start), BattleUi.RED, 32f) { open(stageTab) }.apply {
            BattleUi.addIcon(this, stageTab.icon, 52)
            setPadding(dp(40), dp(10), dp(44), dp(14))
            setBackgroundResource(BattleRepository.drawableId(activity, "btn_red"))
            setShadowLayer(dp(3).toFloat(), 0f, dp(2).toFloat(), Color.argb(200, 60, 10, 0))
        }
        menu.addView(battle, LinearLayout.LayoutParams(dp(340), dp(112)))
        pulse(battle)
        val row = BattleUi.row(this, Gravity.CENTER)
        menuTabs.forEach { tab ->
            row.addView(menuButton(tab, hasNews(tab), open), LinearLayout.LayoutParams(dp(MENU_WIDTH), dp(92)).apply { setMargins(dp(3), dp(10), dp(3), dp(4)) })
        }
        menu.addView(row, BattleUi.wrap())
        // 출격 버튼이 맥박처럼 커질 때 테두리가 잘리지 않도록 여백을 두고 자식이 밖으로 그려지게 합니다.
        menu.clipChildren = false
        menu.clipToPadding = false
        menu.setPadding(dp(12), dp(12), dp(12), dp(8))
        home.clipChildren = false
        home.addView(menu, FrameLayout.LayoutParams(-2, -2, Gravity.END or Gravity.CENTER_VERTICAL).apply { setMargins(0, dp(40), dp(40), 0) })

        debugTools?.let { home.addView(it, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply { setMargins(dp(12), dp(66), 0, 0) }) }
        home
    }

    fun pauseAnimations() = animators.forEach { it.pause() }

    fun stopAnimations() {
        animators.forEach { it.cancel() }
        animators.clear()
    }

    /** 버튼이 천천히 커졌다 작아지게 해서 눈에 띄게 합니다. */
    private fun pulse(view: View) {
        animators += ObjectAnimator.ofPropertyValuesHolder(
            view,
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.04f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.04f),
        ).apply {
            duration = 800
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            start()
        }
    }

    /** news면 오른쪽 위에 빨간 점을 붙여 받을 보상이 있음을 알립니다. */
    private fun menuButton(tab: HubTab, news: Boolean, open: (HubTab) -> Unit): View = FrameLayout(activity).apply {
        val face = BattleUi.column(activity).apply {
            gravity = Gravity.CENTER
            setBackgroundResource(BattleRepository.drawableId(activity, "btn_wood"))
            setPadding(activity.dp(4), activity.dp(6), activity.dp(4), activity.dp(6))
            addView(image(tab.icon), LinearLayout.LayoutParams(activity.dp(44), activity.dp(44)))
            addView(BattleUi.shadowed(BattleUi.label(activity, 15f, Color.WHITE, bold = true, activity.getString(tab.title))).apply { gravity = Gravity.CENTER }, BattleUi.wrap())
        }
        addView(face, FrameLayout.LayoutParams(-1, -1))
        if (news) {
            addView(View(activity).apply { background = BattleUi.rounded(activity, BattleUi.RED, 8, Color.WHITE, 2) }, FrameLayout.LayoutParams(activity.dp(16), activity.dp(16), Gravity.END or Gravity.TOP).apply { setMargins(0, activity.dp(2), activity.dp(2), 0) })
        }
        isClickable = true
        isFocusable = true
        setOnClickListener {
            GameAudio.play(Sfx.TAP)
            open(tab)
        }
    }

    private fun image(name: String) = BattleUi.namedImage(activity, name)

    companion object {
        private const val MENU_WIDTH = 88
    }
}
