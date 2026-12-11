package kr.ac.lecture.mobilegame.game.battle.ui.hub

import android.content.Context
import android.graphics.Color
import android.view.View
import android.widget.LinearLayout
import kr.ac.lecture.mobilegame.R
import kr.ac.lecture.mobilegame.dp
import kr.ac.lecture.mobilegame.game.battle.audio.GameAudio
import kr.ac.lecture.mobilegame.game.battle.audio.Sfx
import kr.ac.lecture.mobilegame.game.battle.rules.MissionState
import kr.ac.lecture.mobilegame.game.battle.ui.BattleUi

/**
 * 미션 목록. 미션마다 지금 단계의 목표·진행 막대·보상을 보여 주고, 목표에 닿으면 「보상 받기」로 경험치와 메밀묵을 받습니다.
 * 받을 수 있는 미션이 맨 위, 모든 단계를 끝낸 미션이 맨 아래에 옵니다.
 */
class MissionTab : HubTab {
    override val title = R.string.hub_tab_mission
    override val icon = "icon_xp"

    override fun hasNews(host: HubHost) = host.rules.missionStates(host.progress).any { it.claimable }

    override fun build(host: HubHost): View {
        val context = host.activity
        val list = BattleUi.column(context)
        val states = host.rules.missionStates(host.progress).sortedBy { if (it.claimable) 0 else if (it.step != null) 1 else 2 }
        for (state in states) list.addView(card(host, state), BattleUi.fillWidth().apply { bottomMargin = context.dp(8) })
        return list
    }

    private fun card(host: HubHost, state: MissionState): View {
        val context = host.activity
        // 모든 단계를 끝낸 미션은 마지막 단계의 목표를 그대로 보여 줍니다.
        val step = state.step ?: state.def.steps.last()
        val done = state.step == null
        val card = BattleUi.card(context).apply { if (done) alpha = 0.6f }
        val row = BattleUi.row(context)
        row.addView(BattleUi.namedImage(context, state.def.icon), LinearLayout.LayoutParams(context.dp(52), context.dp(52)).apply { rightMargin = context.dp(12) })
        val info = BattleUi.column(context)
        info.addView(BattleUi.label(context, 16f, BattleUi.INK, bold = true, state.def.name.format(step.target)), BattleUi.wrap())
        val reward = if (step.buckwheat > 0) context.getString(R.string.mission_reward_both, step.xp, step.buckwheat) else context.getString(R.string.mission_reward_xp, step.xp)
        info.addView(BattleUi.label(context, 13f, BattleUi.MUTED, text = reward), BattleUi.wrap())
        val shown = state.value.coerceAtMost(step.target)
        val progress = BattleUi.row(context)
        progress.addView(bar(context, shown, step.target), LinearLayout.LayoutParams(context.dp(260), context.dp(10)))
        progress.addView(BattleUi.label(context, 12f, BattleUi.INK, bold = true, context.getString(R.string.mission_progress, shown, step.target)), BattleUi.wrap().apply { leftMargin = context.dp(8) })
        info.addView(progress, BattleUi.wrap().apply { topMargin = context.dp(4) })
        row.addView(info, BattleUi.weighted())
        val text = context.getString(if (done) R.string.mission_done else if (state.claimable) R.string.mission_claim else R.string.mission_doing)
        row.addView(
            BattleUi.button(context, text, BattleUi.RED, 14f) {
                host.rules.claimMission(host.progress, state.def.id)?.let {
                    GameAudio.play(Sfx.POT)
                    host.commit(it)
                }
            }.apply { isEnabled = state.claimable },
            LinearLayout.LayoutParams(context.dp(UnitTab.BUTTON_WIDTH), -2),
        )
        card.addView(row, BattleUi.fillWidth())
        return card
    }

    /** 진행 막대: 목표 대비 채운 만큼 금색 */
    private fun bar(context: Context, value: Int, target: Int): View = BattleUi.row(context).apply {
        background = BattleUi.rounded(context, Color.argb(120, 60, 40, 30), 5)
        setPadding(context.dp(2), context.dp(2), context.dp(2), context.dp(2))
        val filled = value.toFloat() / target.coerceAtLeast(1)
        if (filled > 0f) addView(View(context).apply { background = BattleUi.rounded(context, BattleUi.GOLD, 3) }, LinearLayout.LayoutParams(0, -1, filled))
        if (filled < 1f) addView(View(context), LinearLayout.LayoutParams(0, -1, 1f - filled))
    }
}
