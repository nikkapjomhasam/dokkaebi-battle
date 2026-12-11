package kr.ac.lecture.mobilegame.game.battle.ui.hub

import android.app.Activity
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.data.BattleRepository
import kr.ac.lecture.mobilegame.game.battle.rules.PlayerProgress
import kr.ac.lecture.mobilegame.game.battle.ui.BattleUi

/** 위 막대: (하위 화면이면) ◀ 뒤로 · 화면 이름, 오른쪽에 경험치 · 메밀묵. 홈이면 왼쪽에 로고 */
internal object HubTopBar {
    fun build(activity: Activity, tab: HubTab?, progress: PlayerProgress, onBack: () -> Unit): View = with(activity) {
        val bar = BattleUi.row(this).apply {
            setPadding(dp(12), dp(6), dp(16), dp(6))
            setBackgroundColor(Color.argb(if (tab == null) 150 else 225, 34, 26, 22))
        }
        if (tab == null) {
            bar.addView(BattleUi.namedImage(this, "title_logo").apply { adjustViewBounds = true }, LinearLayout.LayoutParams(-2, dp(46)))
        } else {
            bar.addView(BattleUi.button(this, getString(R.string.hub_back), Color.rgb(90, 60, 40), 15f) { onBack() }, BattleUi.wrap())
            bar.addView(BattleUi.label(this, 20f, BattleUi.INK, bold = true, getString(tab.title)).apply {
                gravity = Gravity.CENTER
                setBackgroundResource(BattleRepository.drawableId(activity, "heading_scroll"))
                setPadding(dp(40), dp(4), dp(40), dp(6))
                minWidth = dp(180)
            }, BattleUi.wrap().apply { leftMargin = dp(12) })
        }
        bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        bar.addView(resourceChip(this, R.drawable.icon_xp, getString(R.string.hub_xp, progress.xp)), BattleUi.wrap())
        bar.addView(resourceChip(this, R.drawable.icon_buckwheat, getString(R.string.hub_buckwheat, progress.buckwheat)), BattleUi.wrap().apply { leftMargin = dp(8) })
        bar
    }

    private fun resourceChip(activity: Activity, icon: Int, text: String): View {
        val label: TextView = BattleUi.label(activity, 15f, Color.WHITE, bold = true, text)
        return BattleUi.withIcon(label, icon, 24).apply {
            setPadding(activity.dp(10), activity.dp(4), activity.dp(12), activity.dp(4))
            background = BattleUi.rounded(activity, Color.argb(200, 20, 14, 12), 14, BattleUi.GOLD, 1)
        }
    }
}
